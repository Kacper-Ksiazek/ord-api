package com.ord.testconfig

import com.ord.core.ai_provider_usage.models.AiProviderUsageEntity
import com.ord.core.ai_provider_usage.services.AiProviderUsageService
import com.ord.core.ai_provider_usage.services.impl.AiProviderUsageServiceImpl
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import reactor.core.publisher.Mono
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Wraps the real [AiProviderUsageService] so tests can tell when the fire-and-forget usage saves
 * (`saveOpenAiUsage(...).subscribe()`) of a user have finished, instead of sleeping for a fixed time.
 */
@TestConfiguration
open class AiProviderUsageSaveTrackingTestConfiguration {

    @Bean
    @Primary
    fun saveTrackingAiProviderUsageService(delegate: AiProviderUsageServiceImpl): AiProviderUsageService =
        SaveTrackingAiProviderUsageService(delegate)
}

class SaveTrackingAiProviderUsageService(
    private val delegate: AiProviderUsageService,
) : AiProviderUsageService by delegate {

    override fun saveOpenAiUsage(
        userId: UUID,
        operationType: String,
        model: String,
        inputTokens: Int,
        outputTokens: Int,
    ): Mono<AiProviderUsageEntity> = PendingAiProviderUsageSaves.track(
        userId,
        delegate.saveOpenAiUsage(userId, operationType, model, inputTokens, outputTokens),
    )

    override fun saveElevenLabsUsage(
        userId: UUID,
        operationType: String,
        model: String,
        voiceId: String,
        characterCount: Int,
    ): Mono<AiProviderUsageEntity> = PendingAiProviderUsageSaves.track(
        userId,
        delegate.saveElevenLabsUsage(userId, operationType, model, voiceId, characterCount),
    )
}

/** Per-user count of usage saves that were started but have not completed yet. */
object PendingAiProviderUsageSaves {
    private val pendingByUser = ConcurrentHashMap<UUID, AtomicInteger>()

    fun <T : Any> track(userId: UUID, save: Mono<T>): Mono<T> {
        // Counted when the save is requested (synchronously, before the HTTP response is sent),
        // so a test that already has its response never sees a save that has not been counted yet.
        val pending = pendingByUser.computeIfAbsent(userId) { AtomicInteger() }
        pending.incrementAndGet()
        return save.doFinally { pending.decrementAndGet() }
    }

    /** Blocks until no usage save of [userId] is in flight; fails if that does not happen within [timeout]. */
    fun awaitNoneInFlight(userId: UUID, timeout: Duration = Duration.ofSeconds(10)) {
        val deadline = System.nanoTime() + timeout.toNanos()
        while ((pendingByUser[userId]?.get() ?: 0) > 0) {
            check(System.nanoTime() < deadline) {
                "AI provider usage saves of user $userId still in flight after $timeout"
            }
            Thread.sleep(20)
        }
    }
}
