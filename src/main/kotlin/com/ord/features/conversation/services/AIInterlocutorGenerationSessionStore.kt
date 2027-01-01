package com.ord.features.conversation.services

import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Remembers avatars already shown during this create-flow interlocutor step. Combined with
 * [GenerateAIInterlocutorDataRequest.excludeAvatarIds], this is the strict block set for
 * [AIInterlocutorAvatarSelector]; [GenerateAIInterlocutorDataRequest.recentInterlocutors] only affects ordering.
 *
 * In-memory per JVM process. Heroku web dyno count is not defined in this repo (deploy pushes a
 * single `web` container image); if more than one dyno serves traffic, sessions are not shared.
 * Avatar selection then also depends on client [GenerateAIInterlocutorDataRequest.recentInterlocutors]
 * and DB recents.
 */
@Component
class AIInterlocutorGenerationSessionStore(
    private val clock: Clock = Clock.systemUTC(),
    private val sessionTtl: Duration = DefaultSessionTtl,
    private val maxSessions: Int = DefaultMaxSessions,
) {
    private val sessions = ConcurrentHashMap<String, SessionEntry>()

    /**
     * One create-flow regenerate sequence shares language and type; [GenerateAIInterlocutorDataRequest.topic]
     * is not part of the key (stable regenerate scope, avoids split sessions when topic text shifts).
     */
    fun generationSessionKey(userId: UUID, request: GenerateAIInterlocutorDataRequest): String {
        return "$userId|${request.language}|${request.conversationType}"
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
        val DefaultSessionTtl: Duration = Duration.ofMinutes(30)
        const val DefaultMaxSessions: Int = 5_000
    }
}