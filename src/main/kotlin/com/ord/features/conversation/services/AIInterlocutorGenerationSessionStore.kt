package com.ord.features.conversation.services

import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import org.springframework.stereotype.Component
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Remembers avatars already shown during the create-conversation interlocutor step for one
 * user/topic combination, so regenerate calls avoid repeats even when the client omits them
 * from [GenerateAIInterlocutorDataRequest.recentInterlocutors].
 */
@Component
class AIInterlocutorGenerationSessionStore {
    private val avatarsBySessionKey = ConcurrentHashMap<String, LinkedHashSet<String>>()

    fun generationSessionKey(userId: UUID, request: GenerateAIInterlocutorDataRequest): String {
        val topic = request.topic.trim().lowercase().take(MaxTopicKeyLength)
        return "$userId|${request.language}|${request.conversationType}|$topic"
    }

    fun avatarsShownInSession(sessionKey: String): Set<String> =
        avatarsBySessionKey[sessionKey]?.toSet() ?: emptySet()

    fun rememberAvatar(sessionKey: String, avatarId: String) {
        val normalized = avatarId.trim().uppercase()
        if (normalized.isEmpty() || normalized == ConversationAIBotAvatar.AVATAR_DEFAULT.name) {
            return
        }
        avatarsBySessionKey.compute(sessionKey) { _, existing ->
            (existing ?: linkedSetOf()).also { it.add(normalized) }
        }
    }

    fun clearSession(sessionKey: String) {
        avatarsBySessionKey.remove(sessionKey)
    }

    companion object {
        private const val MaxTopicKeyLength = 200
    }
}