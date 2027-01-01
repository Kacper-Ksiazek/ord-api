package com.ord.features.conversation.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.models.conversation.enums.ConversationType
import com.ord.features.conversation.repositories.InMemoryInterlocutorGenerationSessionRepository
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import reactor.test.StepVerifier

@DisplayName("AIInterlocutorGenerationSessionStore")
class AIInterlocutorGenerationSessionStoreTest {
    @Test
    fun `same user language and type share one session regardless of topic`() {
        val repository = InMemoryInterlocutorGenerationSessionRepository()
        val store = AIInterlocutorGenerationSessionStore(repository = repository)
        val userId = UUID.randomUUID()
        val base = sampleRequest(topic = "Travel goals")

        store.rememberAvatar(userId, base, "AVATAR_ALPHA").block()
        StepVerifier.create(store.avatarsShownInSession(userId, base.copy(topic = "  travel goals  ")))
            .expectNext(setOf("AVATAR_ALPHA"))
            .verifyComplete()
    }

    @Test
    fun `rememberAvatar accumulates ids for session`() {
        val repository = InMemoryInterlocutorGenerationSessionRepository()
        val store = AIInterlocutorGenerationSessionStore(repository = repository)
        val userId = UUID.randomUUID()
        val request = sampleRequest(topic = "Topic")

        store.rememberAvatar(userId, request, "AVATAR_ALPHA").block()
        store.rememberAvatar(userId, request, "AVATAR_BETA").block()
        StepVerifier.create(store.avatarsShownInSession(userId, request))
            .assertNext { shown ->
                shown shouldContain "AVATAR_ALPHA"
                shown shouldContain "AVATAR_BETA"
            }
            .verifyComplete()
    }

    @Test
    fun `session expires after TTL since last access`() {
        val clockHolder = ClockHolder(Instant.parse("2027-01-01T12:00:00Z"))
        val repository = InMemoryInterlocutorGenerationSessionRepository()
        val store = AIInterlocutorGenerationSessionStore(
            repository = repository,
            clock = clockHolder.clock,
            sessionTtl = Duration.ofMinutes(30),
        )
        val userId = UUID.randomUUID()
        val request = sampleRequest(topic = "Topic")

        StepVerifier.create(store.rememberAvatar(userId, request, "AVATAR_ZETA")).verifyComplete()

        clockHolder.advanceMinutes(31)
        StepVerifier.create(store.avatarsShownInSession(userId, request))
            .expectNext(emptySet())
            .verifyComplete()

        store.rememberAvatar(userId, request, "AVATAR_ETA").block()
        StepVerifier.create(store.avatarsShownInSession(userId, request))
            .expectNext(setOf("AVATAR_ETA"))
            .verifyComplete()
    }

    @Test
    fun `two store instances sharing one repository see the same session multi dyno`() {
        val repository = InMemoryInterlocutorGenerationSessionRepository()
        val storeA = AIInterlocutorGenerationSessionStore(repository = repository)
        val storeB = AIInterlocutorGenerationSessionStore(repository = repository)
        val userId = UUID.randomUUID()
        val request = sampleRequest(topic = "If you could travel anywhere, where would you go?")

        StepVerifier.create(storeA.rememberAvatar(userId, request, "AVATAR_ALPHA"))
            .verifyComplete()

        StepVerifier.create(storeB.avatarsShownInSession(userId, request))
            .expectNext(setOf("AVATAR_ALPHA"))
            .verifyComplete()
    }

    private class ClockHolder(initial: Instant) {
        var instant: Instant = initial
        val clock: Clock = object : Clock() {
            override fun getZone() = ZoneOffset.UTC
            override fun withZone(zone: java.time.ZoneId) = this
            override fun instant(): Instant = instant
            override fun millis(): Long = instant.toEpochMilli()
        }

        fun advanceMinutes(minutes: Long) {
            instant = instant.plus(Duration.ofMinutes(minutes))
        }
    }

    private fun sampleRequest(topic: String) = GenerateAIInterlocutorDataRequest(
        topic = topic,
        conversationType = ConversationType.SMALL_TALK,
        language = LanguageName.ENGLISH,
    )
}