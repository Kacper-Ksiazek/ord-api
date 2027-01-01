package com.ord.features.conversation.services

import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Remembers avatars already shown during the create-conversation interlocutor step for one
 * user/topic combination, so regenerate calls avoid repeats even when the client omits them
 * from [GenerateAIInterlocutorDataRequest.recentInterlocutors].
 *
 * In-memory only: a dyno restart clears sessions; avatar selection then relies on random choice
 * among non-blocked avatars plus client [GenerateAIInterlocutorDataRequest.recentInterlocutors] / DB recents.
 */
@Component
class AIInterlocutorGenerationSessionStore(
    private val clock: Clock = Clock.systemUTC(),
    private val sessionTtl: Duration = DefaultSessionTtl,
    private val maxSessions: Int = DefaultMaxSessions,
) {
    private val sessions = ConcurrentHashMap<String, SessionEntry>()

    fun generationSessionKey(userId: UUID, request: GenerateAIInterlocutorDataRequest): String {
        val topic = request.topic.trim().lowercase().take(MaxTopicKeyLength)
        return "$userId|${request.language}|${request.conversationType}|$topic"
    }

    fun avatarsShownInSession(sessionKey: String): Set<String> {
        purgeStaleSessions()
        val entry = sessions[sessionKey] ?: return emptySet()
        if (isExpired(entry, nowMillis())) {
            sessions.remove(sessionKey, entry)
            return emptySet()
        }
        entry.lastAccessedAtMillis = nowMillis()
        return entry.avatarIds.toSet()
    }

    fun rememberAvatar(sessionKey: String, avatarId: String) {
        val normalized = avatarId.trim().uppercase()
        if (normalized.isEmpty() || normalized == ConversationAIBotAvatar.AVATAR_DEFAULT.name) {
            return
        }
        purgeStaleSessions()
        val now = nowMillis()
        sessions.compute(sessionKey) { _, existing ->
            val entry = if (existing == null || isExpired(existing, now)) {
                SessionEntry(lastAccessedAtMillis = now)
            } else {
                existing.lastAccessedAtMillis = now
                existing
            }
            entry.avatarIds.add(normalized)
            entry
        }
        enforceMaxSessions()
    }

    fun clearSession(sessionKey: String) {
        sessions.remove(sessionKey)
    }

    private fun purgeStaleSessions() {
        val now = nowMillis()
        sessions.entries.removeIf { (_, entry) -> isExpired(entry, now) }
    }

    private fun enforceMaxSessions() {
        val overflow = sessions.size - maxSessions
        if (overflow <= 0) {
            return
        }
        sessions.entries
            .sortedBy { it.value.lastAccessedAtMillis }
            .take(overflow)
            .forEach { sessions.remove(it.key, it.value) }
    }

    private fun isExpired(entry: SessionEntry, now: Long): Boolean =
        now - entry.lastAccessedAtMillis > sessionTtl.toMillis()

    private fun nowMillis(): Long = clock.millis()

    private data class SessionEntry(
        val avatarIds: LinkedHashSet<String> = linkedSetOf(),
        var lastAccessedAtMillis: Long,
    )

    companion object {
        private const val MaxTopicKeyLength = 200
        val DefaultSessionTtl: Duration = Duration.ofMinutes(30)
        const val DefaultMaxSessions: Int = 5_000
    }
}