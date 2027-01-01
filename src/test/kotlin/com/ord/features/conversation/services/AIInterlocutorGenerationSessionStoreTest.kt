package com.ord.features.conversation.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.models.conversation.enums.ConversationType
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import java.util.UUID
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("AIInterlocutorGenerationSessionStore")
class AIInterlocutorGenerationSessionStoreTest {
    private val store = AIInterlocutorGenerationSessionStore()

    @Test
    fun `same user topic and type share one session key`() {
        val userId = UUID.randomUUID()
        val request = sampleRequest(topic = "Travel goals")

        val key1 = store.generationSessionKey(userId, request)
        val key2 = store.generationSessionKey(userId, request.copy(topic = "  travel goals  "))

        key1 shouldBe key2
    }

    @Test
    fun `rememberAvatar accumulates ids for session`() {
        val key = "session-a"
        store.rememberAvatar(key, "AVATAR_ALPHA")
        store.rememberAvatar(key, "AVATAR_BETA")

        store.avatarsShownInSession(key) shouldContain "AVATAR_ALPHA"
        store.avatarsShownInSession(key) shouldContain "AVATAR_BETA"
    }

    private fun sampleRequest(topic: String) = GenerateAIInterlocutorDataRequest(
        topic = topic,
        conversationType = ConversationType.SMALL_TALK,
        language = LanguageName.ENGLISH,
    )
}