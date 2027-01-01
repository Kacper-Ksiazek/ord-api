package com.ord.features.conversation.services

import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.repositories.InterlocutorGenerationSessionRepository
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.time.Clock
import java.time.Duration
import java.util.UUID

/**
 * Remembers avatars already shown during the create-conversation interlocutor step for one
 * user / language / conversation type, so regenerate calls avoid repeats even when the client
 * omits them from [GenerateAIInterlocutorDataRequest.recentInterlocutors] (e.g. Heroku
 * multi-dyno, where in-memory state would not be shared).
 *
 * Persisted in PostgreSQL with TTL from [lastAccessedAt]. A dyno restart only loses in-flight
 * requests; selection then relies on client [recentInterlocutors] / DB recents until the next
 * successful remember.
 *
 * Session scope intentionally excludes [GenerateAIInterlocutorDataRequest.topic]: the frontend
 * regenerate call uses a stable type + language for one create-flow session, while topic strings
 * can differ in casing or change in the picker without meaning a new avatar pool.
 */
@Service
class AIInterlocutorGenerationSessionStore(
    private val repository: InterlocutorGenerationSessionRepository,
    private val clock: Clock = Clock.systemUTC(),
    private val sessionTtl: Duration = DefaultSessionTtl,
) {
    fun avatarsShownInSession(userId: UUID, request: GenerateAIInterlocutorDataRequest): Mono<Set<String>> {
        val accessedAfter = clock.instant().minus(sessionTtl)
        return repository.findAvatarIdsIfFresh(
            userId = userId,
            language = request.language,
            conversationType = request.conversationType,
            accessedAfter = accessedAfter,
        )
    }

    fun rememberAvatar(userId: UUID, request: GenerateAIInterlocutorDataRequest, avatarId: String): Mono<Void> {
        val normalized = avatarId.trim().uppercase()
        if (normalized.isEmpty() || normalized == ConversationAIBotAvatar.AVATAR_DEFAULT.name) {
            return Mono.empty()
        }

        val now = clock.instant()
        val accessedAfter = now.minus(sessionTtl)

        return repository
            .findAvatarIdsIfFresh(
                userId = userId,
                language = request.language,
                conversationType = request.conversationType,
                accessedAfter = accessedAfter,
            )
            .map { existing ->
                linkedSetOf<String>().apply {
                    addAll(existing)
                    add(normalized)
                }
            }
            .flatMap { merged ->
                repository.saveAvatarIds(
                    userId = userId,
                    language = request.language,
                    conversationType = request.conversationType,
                    avatarIds = merged,
                    lastAccessedAt = now,
                )
            }
    }

    companion object {
        val DefaultSessionTtl: Duration = Duration.ofMinutes(30)
    }
}