package com.ord.core.ai_provider

import com.ord.core.ai_provider.services.impl.OpenAIRetryPolicy
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.longs.shouldBeBetween
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.web.reactive.function.client.WebClientResponseException
import reactor.core.publisher.Mono
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger

@DisplayName("OpenAIRetryPolicy")
class OpenAIRetryPolicyTest {

    private val policy = OpenAIRetryPolicy(
        maxRetries = 3,
        baseBackoff = Duration.ofMillis(1),
        maxBackoff = Duration.ofMillis(50),
    )

    private fun openAIError(
        status: HttpStatus,
        code: String? = null,
        headers: HttpHeaders = HttpHeaders(),
    ): WebClientResponseException {
        val body = code?.let { """{"error":{"code":"$it","message":"boom","type":"invalid_request_error"}}""" } ?: ""
        return WebClientResponseException.create(
            status.value(),
            status.reasonPhrase,
            headers,
            body.toByteArray(StandardCharsets.UTF_8),
            StandardCharsets.UTF_8,
        )
    }

    /** Fails with [failure] on every attempt and returns how many attempts were made. */
    private fun attemptsUntilGivingUp(failure: Throwable, canRetry: () -> Boolean = { true }): Int {
        val attempts = AtomicInteger()
        shouldThrow<Throwable> {
            Mono.defer { attempts.incrementAndGet(); Mono.error<String>(failure) }
                .retryWhen(policy.toRetry(label = "TEST", canRetry = canRetry))
                .block()
        }
        return attempts.get()
    }

    @Nested
    @DisplayName("Retryable")
    inner class Retryable {

        @Test
        fun `5xx gateway and server errors are retried`() {
            listOf(HttpStatus.INTERNAL_SERVER_ERROR, HttpStatus.BAD_GATEWAY, HttpStatus.SERVICE_UNAVAILABLE, HttpStatus.GATEWAY_TIMEOUT)
                .forEach { policy.isRetryable(openAIError(it)) shouldBe true }
        }

        @Test
        fun `429 rate limit is retried`() {
            policy.isRetryable(openAIError(HttpStatus.TOO_MANY_REQUESTS, code = "rate_limit_exceeded")) shouldBe true
        }

        @Test
        fun `400 invalid_prompt is retried because moderation flags harmless prompts at random`() {
            policy.isRetryable(openAIError(HttpStatus.BAD_REQUEST, code = "invalid_prompt")) shouldBe true
        }

        @Test
        fun `network errors and timeouts are retried`() {
            policy.isRetryable(IOException("connection reset")) shouldBe true
            policy.isRetryable(TimeoutException("read timeout")) shouldBe true
        }

        @Test
        fun `retryable failure is attempted once plus maxRetries times`() {
            attemptsUntilGivingUp(openAIError(HttpStatus.SERVICE_UNAVAILABLE)) shouldBe 4
        }

        @Test
        fun `request succeeds when a retry passes`() {
            val attempts = AtomicInteger()
            val result = Mono.defer {
                if (attempts.incrementAndGet() < 3) Mono.error(openAIError(HttpStatus.BAD_REQUEST, code = "invalid_prompt"))
                else Mono.just("ok")
            }
                .retryWhen(policy.toRetry(label = "TEST"))
                .block()

            result shouldBe "ok"
            attempts.get() shouldBe 3
        }
    }

    @Nested
    @DisplayName("Not retryable")
    inner class NotRetryable {

        @Test
        fun `other 400 errors fail immediately`() {
            policy.isRetryable(openAIError(HttpStatus.BAD_REQUEST, code = "invalid_value")) shouldBe false
            attemptsUntilGivingUp(openAIError(HttpStatus.BAD_REQUEST, code = "invalid_value")) shouldBe 1
        }

        @Test
        fun `401 and 404 fail immediately`() {
            policy.isRetryable(openAIError(HttpStatus.UNAUTHORIZED)) shouldBe false
            policy.isRetryable(openAIError(HttpStatus.NOT_FOUND)) shouldBe false
        }

        @Test
        fun `429 with exhausted quota fails immediately`() {
            policy.isRetryable(openAIError(HttpStatus.TOO_MANY_REQUESTS, code = "insufficient_quota")) shouldBe false
        }

        @Test
        fun `canRetry false stops retries, e g after a streamed delta reached the client`() {
            attemptsUntilGivingUp(openAIError(HttpStatus.SERVICE_UNAVAILABLE), canRetry = { false }) shouldBe 1
        }
    }

    @Nested
    @DisplayName("Backoff")
    inner class Backoff {

        private val slowPolicy = OpenAIRetryPolicy(
            maxRetries = 3,
            baseBackoff = Duration.ofSeconds(2),
            maxBackoff = Duration.ofSeconds(30),
        )

        @Test
        fun `exponential backoff with jitter stays within 50-150 percent`() {
            val failure = openAIError(HttpStatus.SERVICE_UNAVAILABLE)
            slowPolicy.delayFor(failure, retryIndex = 0).toMillis().shouldBeBetween(1_000, 3_000)
            slowPolicy.delayFor(failure, retryIndex = 2).toMillis().shouldBeBetween(4_000, 12_000)
        }

        @Test
        fun `Retry-After header is honored`() {
            val headers = HttpHeaders().apply { set(HttpHeaders.RETRY_AFTER, "7") }
            slowPolicy.delayFor(openAIError(HttpStatus.TOO_MANY_REQUESTS, headers = headers), retryIndex = 0) shouldBe Duration.ofSeconds(7)
        }

        @Test
        fun `retry-after-ms header is honored`() {
            val headers = HttpHeaders().apply { set("retry-after-ms", "1500") }
            slowPolicy.delayFor(openAIError(HttpStatus.TOO_MANY_REQUESTS, headers = headers), retryIndex = 0) shouldBe Duration.ofMillis(1_500)
        }

        @Test
        fun `delay is capped at maxBackoff`() {
            val headers = HttpHeaders().apply { set(HttpHeaders.RETRY_AFTER, "600") }
            slowPolicy.delayFor(openAIError(HttpStatus.TOO_MANY_REQUESTS, headers = headers), retryIndex = 0) shouldBe Duration.ofSeconds(30)
            slowPolicy.delayFor(openAIError(HttpStatus.SERVICE_UNAVAILABLE), retryIndex = 10) shouldBe Duration.ofSeconds(30)
        }
    }
}
