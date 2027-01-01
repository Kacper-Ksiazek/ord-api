package com.ord.features.conversation.repositories

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.models.conversation.enums.ConversationType
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import reactor.core.publisher.Mono

/**
 * Test-only persistence for [com.ord.features.conversation.services.AIInterlocutorGenerationSessionStore].
 */
class InMemoryInterlocutorGenerationSessionRepository : InterlocutorGenerationSessionRepository {
    private data class Row(
        var avatarIds: LinkedHashSet<String>,
        var lastAccessedAt: Instant,
    )

    private val rows = ConcurrentHashMap<Triple<UUID, LanguageName, ConversationType>, Row>()

    override fun findAvatarIdsIfFresh(
        userId: UUID,
        language: LanguageName,
        conversationType: ConversationType,
        accessedAfter: Instant,
    ): Mono<Set<String>> {
        val key = Triple(userId, language, conversationType)
        val row = rows[key] ?: return Mono.just(emptySet())
        if (row.lastAccessedAt.isBefore(accessedAfter)) {
            rows.remove(key, row)
            return Mono.just(emptySet())
        }
        return Mono.just(row.avatarIds.toSet())
    }

    override fun saveAvatarIds(
        userId: UUID,
        language: LanguageName,
        conversationType: ConversationType,
        avatarIds: Collection<String>,
        lastAccessedAt: Instant,
    ): Mono<Void> {
        val key = Triple(userId, language, conversationType)
        rows[key] = Row(avatarIds.mapTo(linkedSetOf()) { it.uppercase() }, lastAccessedAt)
        return Mono.empty()
    }
}