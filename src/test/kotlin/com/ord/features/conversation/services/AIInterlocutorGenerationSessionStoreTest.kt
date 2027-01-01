package com.ord.features.conversation.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.models.conversation.enums.ConversationType
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("AIInterlocutorGenerationSessionStore")
class AIInterlocutorGenerationSessionStoreTest {
    @Test
    fun `session key ignores topic so regenerates share one session`() {
        val store = AIInterlocutorGenerationSessionStore()
        val userId = UUID.randomUUID()
        val request = sampleRequest(topic = "Travel goals")

        val key1 = store.generationSessionKey(userId, request)
        val key2 = store.generationSessionKey(userId, request.copy(topic = "  different topic  "))

        key1 shouldBe key2
    }

    @Test
    fun `rememberAvatar accumulates ids for session`() {
        val store = AIInterlocutorGenerationSessionStore()
        val key = "session-a"
        store.rememberAvatar(key, "AVATAR_ALPHA")
        store.rememberAvatar(key, "AVATAR_BETA")

        store.avatarsShownInSession(key) shouldContain "AVATAR_ALPHA"
        store.avatarsShownInSession(key) shouldContain "AVATAR_BETA"
    }

    @Test
    fun `session expires after TTL since last access`() {
        val clockHolder = ClockHolder(Instant.parse("2027-01-01T12:00:00Z"))
        val store = AIInterlocutorGenerationSessionStore(
            clock = clockHolder.clock,
            sessionTtl = Duration.ofMinutes(30),
        )
        val key = "ttl-key"
        store.rememberAvatar(key, "AVATAR_ZETA")

        clockHolder.advanceMinutes(31)
        store.avatarsShownInSession(key) shouldBe emptySet()
        store.rememberAvatar(key, "AVATAR_ETA")
        store.avatarsShownInSession(key) shouldBe setOf("AVATAR_ETA")
    }

    @Test
    fun `new store instance after restart has no sessions`() {
        val store = AIInterlocutorGenerationSessionStore()
        store.rememberAvatar("restart-key", "AVATAR_ALPHA")

        val afterRestart = AIInterlocutorGenerationSessionStore()
        afterRestart.avatarsShownInSession("restart-key") shouldBe emptySet()
    }

    @Test
    fun `oldest sessions evicted when maxSessions exceeded`() {
        val clockHolder = ClockHolder(Instant.parse("2027-01-01T12:00:00Z"))
        val store = AIInterlocutorGenerationSessionStore(
            clock = clockHolder.clock,
            sessionTtl = Duration.ofHours(1),
            maxSessions = 2,
        )
        store.rememberAvatar("session-1", "AVATAR_ALPHA")
        clockHolder.advanceMinutes(1)
        store.rememberAvatar("session-2", "AVATAR_BETA")
        clockHolder.advanceMinutes(1)
        store.rememberAvatar("session-3", "AVATAR_GAMMA")

        store.avatarsShownInSession("session-1") shouldBe emptySet()
        store.avatarsShownInSession("session-2") shouldContain "AVATAR_BETA"
        store.avatarsShownInSession("session-3") shouldContain "AVATAR_GAMMA"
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