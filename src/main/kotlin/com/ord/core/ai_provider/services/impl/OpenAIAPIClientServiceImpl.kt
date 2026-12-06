package com.ord.core.ai_provider.services.impl

import tools.jackson.core.json.JsonReadFeature
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.json.JsonMapper
import com.ord.shared.utils.OrdJsonMapper
import com.ord.config.properties.OpenAIProperties
import com.ord.core.ai_provider.dto.OpenAIResponse
import com.ord.core.ai_provider.dto.factories.OpenAIRequestFactory
import com.ord.core.ai_provider.dto.helpers.StreamCompletedPayload
import com.ord.core.ai_provider.enums.StreamedOpenAIResponseType
import com.ord.core.ai_provider.services.Emitter
import com.ord.core.ai_provider.services.OpenAIAPIClientService
import com.ord.core.ai_provider.timing.OpenAICallTiming
import com.ord.core.ai_provider.timing.OpenAICallTimingRecorder
import com.ord.core.ai_provider_usage.services.AiProviderUsageService
import com.ord.exceptions.REST.BadGatewayException
import com.ord.shared.prompts.AvailableAIModels
import com.ord.shared.prompts.Prompt
import com.ord.shared.prompts.structured_outputs.base.StructuredOutputTemplate
import com.ord.shared.utils.Console
import org.springframework.core.env.Environment
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.WebClientResponseException
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import reactor.core.publisher.Sinks
import reactor.core.scheduler.Schedulers
import java.time.Duration
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

@Service
@Profile("!e2e")
class OpenAIAPIClientServiceImpl(
    private val openAIRequestFactory: OpenAIRequestFactory,
    private val openAIProperties: OpenAIProperties,
    private val webClient: WebClient,
    private val env: Environment,
    private val aiProviderUsageService: AiProviderUsageService,
    private val timingRecorders: List<OpenAICallTimingRecorder>,
) : OpenAIAPIClientService {
    private val retryPolicy = OpenAIRetryPolicy(
        maxRetries = openAIProperties.retryMaxAttempts,
        baseBackoff = Duration.ofSeconds(openAIProperties.retryBackoffSeconds),
        maxBackoff = Duration.ofSeconds(openAIProperties.retryMaxBackoffSeconds),
    )

    private val objectMapper: JsonMapper = OrdJsonMapper.instance.rebuild()
        .enable(JsonReadFeature.ALLOW_SINGLE_QUOTES)
        .build()

    val isTestingEnv: Boolean = env.activeProfiles.contains("test")

    override fun <T : Any> makeRequest(
        aiResponseType: TypeReference<T>,

        prompt: String,

        userId: UUID,
        gptTokensUsageLogKey: String,
        structuredOutput: StructuredOutputTemplate?,

        saveLog: (openAIResponse: OpenAIResponse) -> Unit,
        validateResponseBody: (parsedResponseBody: T?) -> Boolean,
        parseResponseBody: (responseBody: T) -> T,
        trackUsage: Boolean,
    ): Mono<T> {
        val openAIRequest = openAIRequestFactory.createRequest(prompt, structuredOutput = structuredOutput)
        val model = openAIRequest.model

        val enhancedSaveLog: (OpenAIResponse) -> Unit = { openAIResponse ->
            saveLog(openAIResponse)

            if (trackUsage) aiProviderUsageService.saveOpenAiUsage(
                userId = userId,
                operationType = gptTokensUsageLogKey,
                model = model,
                inputTokens = openAIResponse.usage.input_tokens,
                outputTokens = openAIResponse.usage.output_tokens,
            ).subscribe()
        }

        return attemptRequest(
            openAIRequest,
            model,
            gptTokensUsageLogKey,
            aiResponseType,
            enhancedSaveLog,
            validateResponseBody,
            parseResponseBody,
            0
        )
    }

    override fun <T : Any> makeRequest(
        aiResponseType: TypeReference<T>,
        prompt: Prompt,
        userId: UUID,
        gptTokensUsageLogKey: String,
        saveLog: (OpenAIResponse) -> Unit,
        validateResponseBody: (T?) -> Boolean,
        parseResponseBody: (T) -> T,
        trackUsage: Boolean,
    ): Mono<T> {
        return makeRequest(
            aiResponseType = aiResponseType,
            prompt = prompt.toString(),
            userId = userId,
            gptTokensUsageLogKey = gptTokensUsageLogKey,
            structuredOutput = prompt.variant.structuredOutput,
            saveLog = saveLog,
            validateResponseBody = validateResponseBody,
            parseResponseBody = parseResponseBody,
            trackUsage = trackUsage,
        )
    }

    private fun <T : Any> attemptRequest(
        openAIRequest: Any,
        model: String,
        operation: String,
        aiResponseType: TypeReference<T>,
        saveLog: (openAIResponse: OpenAIResponse) -> Unit,
        validateResponseBody: (parsedResponseBody: T?) -> Boolean,
        parseResponseBody: (responseBody: T) -> T,
        attemptNumber: Int
    ): Mono<T> {
        if (attemptNumber > openAIProperties.maximumNumberOfOpenAIAPIRequestAttempts) {
            return Mono.error(BadGatewayException("AI service could not generate a valid response after $attemptNumber attempts. Please try again."))
        }

        // Each HTTP attempt (including retries) is timed from its own subscription.
        return Mono.defer {
            val startedAt = System.nanoTime()
            webClient.post()
                .uri(openAIProperties.apiUrl)
                .bodyValue(openAIRequest)
                .retrieve()
                .bodyToMono(String::class.java)
                .timeout(Duration.ofSeconds(openAIProperties.readTimeoutSeconds.toLong()))
                .map { rawResponse -> rawResponse to millisSince(startedAt) }
        }
            .retryWhen(retryPolicy.toRetry(label = "OPENAI API"))
            .flatMap { (rawResponse, totalMillis) ->
                try {
                    val response = objectMapper.readValue(rawResponse, OpenAIResponse::class.java)
                    recordTiming(
                        OpenAICallTiming(
                            operation = operation,
                            model = model,
                            streamed = false,
                            timeToFirstTokenMillis = null,
                            totalMillis = totalMillis,
                            inputTokens = response.usage.input_tokens,
                            outputTokens = response.usage.output_tokens,
                        )
                    )
                    Mono.just(response)
                } catch (e: Exception) {
                    Console.printRed("\n🚨 [DESERIALIZATION ERROR]")
                    Console.printRed("Failed to deserialize OpenAI response")
                    Console.printRed("Error: ${e.message}")
                    e.printStackTrace()
                    Mono.error(e)
                }
            }
            .doOnError { error ->
                Console.printRed("\n🚨 [OPENAI API ERROR]")
                Console.printRed("Error Type: ${error::class.simpleName}")
                Console.printRed("Error Message: ${error.message}")

                if (error is WebClientResponseException) {
                    Console.printRed("Status Code: ${error.statusCode}")
                    Console.printRed("Response Body: ${error.responseBodyAsString}")
                    Console.printRed("Request URL: ${openAIProperties.apiUrl}")
                    Console.printRed("\nRequest Body:")
                    try {
                        Console.printRed(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(openAIRequest))
                    } catch (e: Exception) {
                        Console.printRed("Failed to serialize request: ${e.message}")
                    }
                }

                error.printStackTrace()
            }
            .doOnNext { response ->
                saveLog(response)
            }
            .flatMap { response ->
                val parsedResponseBody = try {
                    parseResponseBody(objectMapper.readValue(response.data, aiResponseType))
                } catch (e: Exception) {
                    Console.printRed("\n🚨 [OPENAI REQUEST PARSING ERROR] Exception: ${e.message}")
                    Console.printRed("Response data type: ${response.data.javaClass.name}")
                    Console.printRed("Response data content: ${response.data}")
                    println(e)
                    null
                }

                if (parsedResponseBody != null && validateResponseBody(parsedResponseBody)) {
                    Mono.just(parsedResponseBody)
                } else {
                    attemptRequest(
                        openAIRequest,
                        model,
                        operation,
                        aiResponseType,
                        saveLog,
                        validateResponseBody,
                        parseResponseBody,
                        attemptNumber + 1
                    )
                }
            }
            .onErrorMap(::mapOpenAIClientError)
    }

    private fun mapOpenAIClientError(throwable: Throwable): BadGatewayException =
        when (throwable) {
            is BadGatewayException -> throwable
            is WebClientResponseException -> BadGatewayException(
                "OpenAI request failed with status ${throwable.statusCode.value()}: ${throwable.responseBodyAsString.ifBlank { throwable.message }}"
            )

            else -> BadGatewayException(
                "OpenAI request failed: ${throwable.message ?: throwable::class.simpleName}"
            )
        }

    override fun openSimpleStringStream(
        prompt: String,

        userId: UUID,
        gptTokensUsageLogKey: String,

        onChunkReceived: (String) -> Unit,
        onError: (Throwable) -> Unit,
        onComplete: (Pair<StreamCompletedPayload<String>, Emitter>) -> Unit,
    ): Flux<String> {
        return makeStreamedRequest<String>(
            prompt = prompt,
            operation = gptTokensUsageLogKey,
            onError = onError,
            onComplete = { (payload, emitter) ->
                onComplete(Pair(payload, emitter))

                aiProviderUsageService.saveOpenAiUsage(
                    userId = userId,
                    operationType = gptTokensUsageLogKey,
                    model = AvailableAIModels.DEFAULT.model,
                    inputTokens = payload.inputTokens,
                    outputTokens = payload.outputTokens,
                ).subscribe()
            },
            onDeltaReceived = { (delta, emitter) ->
                emitter.tryEmitNext(delta)
            }
        )
    }

    override fun <TStreamedItem> openStructuredArrayStream(
        prompt: String,
        streamedItemType: TypeReference<TStreamedItem>,

        userId: UUID,
        gptTokensUsageLogKey: String,

        onItemReceived: (TStreamedItem) -> Unit,
        onError: (Throwable) -> Unit,
        onComplete: (() -> Unit)?
    ): Flux<String> {
        var parsingItemBuffer: String = "";

        val separator = OpenAIAPIClientService.STREAMING_CONTENT_SEPARATOR
        val separatorRegex = Regex(Regex.escape(separator))

        return makeStreamedRequest<String>(
            prompt = prompt,
            operation = gptTokensUsageLogKey,
            onError = onError,
            onComplete = { (payload, emitter) ->
                // Parse any remaining content in the buffer (handles the last item without trailing separator)
                if (parsingItemBuffer.isNotBlank()) {
                    try {
                        val parsedItem = parseStreamedItem(parsingItemBuffer, separator, streamedItemType)

                        if (parsedItem != null) {
                            onItemReceived(parsedItem)
                            emitter.tryEmitNext(objectMapper.writeValueAsString(parsedItem))
                        }
                    } catch (e: Exception) {
                        // Log or ignore parsing errors for incomplete buffer
                        Console.printRed("\n⚠️ [STREAMING PARSER] Failed to parse remaining buffer: ${e.message}")
                    }
                }

                // Save token usage but don't emit final content to client
                aiProviderUsageService.saveOpenAiUsage(
                    userId = userId,
                    operationType = gptTokensUsageLogKey,
                    model = AvailableAIModels.DEFAULT.model,
                    inputTokens = payload.inputTokens,
                    outputTokens = payload.outputTokens,
                ).subscribe()

                // Allow custom onComplete logic if provided
                onComplete?.invoke()
            },
            onDeltaReceived = { (delta, emitter) ->
                parsingItemBuffer += delta

                if (separatorRegex.containsMatchIn(parsingItemBuffer)) {
                    try {
                        val parsedItem = parseStreamedItem(parsingItemBuffer, separator, streamedItemType)

                        if (parsedItem != null) {
                            onItemReceived(parsedItem)

                            emitter.tryEmitNext(objectMapper.writeValueAsString(parsedItem))
                        }
                    } catch (e: Exception) {
                        // Log and skip malformed JSON items (e.g., extra characters from AI)
                        Console.printRed("\n⚠️ [STREAMING PARSER] Failed to parse item: ${e.message}")
                        Console.printYellow("Buffer content: $parsingItemBuffer")
                    }

                    parsingItemBuffer = ""
                }
            }
        )
    }

    // ----
    // Utils
    // ----

    private fun millisSince(startedAtNanos: Long): Long = (System.nanoTime() - startedAtNanos) / 1_000_000

    /** Timing is diagnostics only: a failing recorder must never break the AI call. */
    private fun recordTiming(timing: OpenAICallTiming) {
        timingRecorders.forEach { recorder ->
            try {
                recorder.record(timing)
            } catch (e: Exception) {
                Console.printYellow("\n⚠️ [OPENAI TIMING] ${recorder::class.simpleName} failed: ${e.message}")
            }
        }
    }

    private fun <TStreamedItem> parseStreamedItem(
        buffer: String,
        separator: String,
        streamedItemType: TypeReference<TStreamedItem>
    ): TStreamedItem? {
        return objectMapper.readValue(
            buffer
                .replace(separator, "")
                .replace("\n", "")
                .trim(),
            streamedItemType
        )
    }

    private fun <TStreamedChunk> makeStreamedRequest(
        prompt: String,
        operation: String,
        onError: (Throwable) -> Unit,
        onDeltaReceived: (Pair<String, Emitter>) -> Unit,
        onComplete: (Pair<StreamCompletedPayload<String>, Emitter>) -> Unit
    ): Flux<String> {
        val emitter: Emitter = Sinks.many().unicast().onBackpressureBuffer<String>()
        var accumulatedContent = StringBuilder()  // Accumulate content as it streams

        val request = openAIRequestFactory.createRequest(
            prompt = prompt,
            stream = true,
            context = "Return a plain text"
        )

        // Timing of the current HTTP attempt; reset on every (re)subscription.
        val attemptStartedAt = AtomicLong()
        val firstTokenAt = AtomicLong()
        // Once a delta reached the client, a retry would duplicate the streamed text.
        val deltaEmitted = AtomicBoolean(false)

        @Suppress("CallingSubscribeInNonBlockingScope")
        Flux.defer {
            attemptStartedAt.set(System.nanoTime())
            firstTokenAt.set(0)
            webClient.post()
                .uri(openAIProperties.apiUrl)
                .bodyValue(request)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .retrieve()
                .bodyToFlux(String::class.java)
                .timeout(Duration.ofSeconds(openAIProperties.readTimeoutSeconds.toLong()))
        }
            .retryWhen(
                retryPolicy.toRetry(
                    label = "OPENAI STREAMING API",
                    canRetry = { !deltaEmitted.get() },
                    // Reset accumulated content on retry to prevent duplication
                    beforeRetry = { accumulatedContent.clear() },
                )
            )
            .doOnError { error ->
                val mappedError = mapOpenAIClientError(error)
                emitter.tryEmitError(mappedError)
                emitter.tryEmitComplete()
                onError(mappedError)
            }
            .doOnNext { chunk ->
                try {
                    val jsonNode = objectMapper.readTree(chunk)
                    val type = StreamedOpenAIResponseType.fromRawType(jsonNode["type"]?.asString()!!)

                    when (type) {
                        StreamedOpenAIResponseType.RESPONSE_OUTPUT_TEXT_DELTA -> {
                            val delta = type.extractRelevantValue(jsonNode)

                            if (delta != null) {
                                firstTokenAt.compareAndSet(0, System.nanoTime())
                                deltaEmitted.set(true)
                                accumulatedContent.append(delta)  // Accumulate delta
                                onDeltaReceived(Pair(delta, emitter))
                            }
                        }

                        StreamedOpenAIResponseType.RESPONSE_COMPLETED -> {
                            val usage = jsonNode.get("response")?.get("usage")
                            val startedAt = attemptStartedAt.get()
                            val firstToken = firstTokenAt.get()

                            recordTiming(
                                OpenAICallTiming(
                                    operation = operation,
                                    model = request.model,
                                    streamed = true,
                                    timeToFirstTokenMillis = if (firstToken == 0L) null else (firstToken - startedAt) / 1_000_000,
                                    totalMillis = millisSince(startedAt),
                                    inputTokens = usage?.get("input_tokens")?.asInt() ?: 0,
                                    outputTokens = usage?.get("output_tokens")?.asInt() ?: 0,
                                )
                            )

                            onComplete(
                                Pair(
                                    StreamCompletedPayload(
                                        finalContent = accumulatedContent.toString(),  // Use accumulated content
                                        inputTokens = usage?.get("input_tokens")?.asInt() ?: 0,
                                        outputTokens = usage?.get("output_tokens")?.asInt() ?: 0
                                    ),
                                    emitter
                                )
                            )
                        }

                        StreamedOpenAIResponseType.RESPONSE_ERROR -> throw Exception()

                        else -> {}

                    }
                } catch (exception: Exception) {
                    println(exception)
                    emitter.tryEmitError(exception)
                    return@doOnNext
                }
            }
            .doOnComplete {
                emitter.tryEmitComplete()
            }
            .subscribe()

        val flux = emitter.asFlux()

        return if (isTestingEnv) {
            // For tests: collect all items on a blocking-friendly scheduler, then emit as Flux
            Flux.defer {
                flux.collectList()
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMapMany { Flux.fromIterable(it) }
            }.onErrorMap(::mapOpenAIClientError)
        } else {
            // For production: stream each chunk
            flux.onErrorMap(::mapOpenAIClientError)
        }

    }
}