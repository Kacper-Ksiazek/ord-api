package com.ord.core.ai_provider.services.impl

import com.ord.shared.utils.Console
import org.springframework.http.HttpHeaders
import org.springframework.web.reactive.function.client.WebClientRequestException
import org.springframework.web.reactive.function.client.WebClientResponseException
import reactor.core.publisher.Mono
import reactor.util.retry.Retry
import java.io.IOException
import java.net.ConnectException
import java.time.Duration
import java.util.concurrent.TimeoutException
import kotlin.random.Random

/**
 * Decides which OpenAI failures are worth repeating and how long to wait between attempts.
 *
 * Retried: network errors and timeouts, `429` (except an exhausted quota), `5xx` gateway/server
 * errors, and `400 invalid_prompt` — OpenAI's moderation flags harmless prompts at random, so a
 * repeat usually passes. Every other `4xx` fails immediately, because repeating it cannot help.
 */
class OpenAIRetryPolicy(
    private val maxRetries: Int,
    private val baseBackoff: Duration,
    private val maxBackoff: Duration,
    private val random: Random = Random.Default,
) {
    companion object {
        private val RETRYABLE_STATUS_CODES = setOf(429, 500, 502, 503, 504)
        private const val INVALID_PROMPT_CODE = "invalid_prompt"
        private const val INSUFFICIENT_QUOTA_CODE = "insufficient_quota"
        private const val RETRY_AFTER_MS_HEADER = "retry-after-ms"
        private val ERROR_CODE_REGEX = Regex("\"code\"\\s*:\\s*\"([^\"]+)\"")
    }

    fun isRetryable(throwable: Throwable): Boolean = when (throwable) {
        is WebClientResponseException -> {
            val status = throwable.statusCode.value()
            val code = errorCode(throwable)
            when {
                status == 400 -> code == INVALID_PROMPT_CODE
                status == 429 -> code != INSUFFICIENT_QUOTA_CODE
                else -> status in RETRYABLE_STATUS_CODES
            }
        }

        is TimeoutException, is ConnectException, is IOException, is WebClientRequestException -> true
        else -> false
    }

    /** Honors `Retry-After` when OpenAI sends it, otherwise exponential backoff with jitter; capped at [maxBackoff]. */
    fun delayFor(throwable: Throwable, retryIndex: Long): Duration {
        val requested = (throwable as? WebClientResponseException)?.let(::retryAfter)
        val delay = requested ?: run {
            val exponential = baseBackoff.toMillis() * (1L shl retryIndex.coerceAtMost(16).toInt())
            Duration.ofMillis((exponential * random.nextDouble(0.5, 1.5)).toLong())
        }
        return if (delay > maxBackoff) maxBackoff else delay
    }

    /**
     * @param canRetry extra gate checked before each retry, e.g. "nothing was streamed to the client yet".
     * @param beforeRetry runs right before a retry is scheduled, e.g. to reset accumulated content.
     */
    fun toRetry(
        label: String,
        canRetry: () -> Boolean = { true },
        beforeRetry: () -> Unit = {},
    ): Retry = Retry.from { signals ->
        signals.concatMap { signal ->
            val failure = signal.failure()
            val retryIndex = signal.totalRetries()

            if (retryIndex >= maxRetries || !isRetryable(failure) || !canRetry()) {
                Mono.error(failure)
            } else {
                val delay = delayFor(failure, retryIndex)
                Console.printYellow("\n⚠️ [$label RETRY] ${retryIndex + 1}/$maxRetries in ${delay.toMillis()} ms")
                Console.printYellow("Retrying due to: ${describe(failure)}")
                beforeRetry()
                Mono.delay(delay).thenReturn(signal)
            }
        }
    }

    private fun retryAfter(exception: WebClientResponseException): Duration? {
        val headers = exception.headers
        headers.getFirst(RETRY_AFTER_MS_HEADER)?.toDoubleOrNull()?.let { return Duration.ofMillis(it.toLong()) }
        return headers.getFirst(HttpHeaders.RETRY_AFTER)?.toDoubleOrNull()?.let { Duration.ofMillis((it * 1000).toLong()) }
    }

    private fun errorCode(exception: WebClientResponseException): String? =
        ERROR_CODE_REGEX.find(exception.responseBodyAsString)?.groupValues?.get(1)

    private fun describe(failure: Throwable): String = when (failure) {
        is WebClientResponseException ->
            "${failure.statusCode.value()} ${errorCode(failure) ?: failure.statusText}"

        else -> "${failure::class.simpleName} - ${failure.message}"
    }
}
