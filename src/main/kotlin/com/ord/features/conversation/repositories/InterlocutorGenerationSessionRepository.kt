package com.ord.features.conversation.repositories

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.models.conversation.enums.ConversationType
import java.time.Instant
import java.util.UUID
import reactor.core.publisher.Mono

interface InterlocutorGenerationSessionRepository {
    fun findAvatarIdsIfFresh(
        userId: UUID,
        language: LanguageName,
        conversationType: ConversationType,
        accessedAfter: Instant,
    ): Mono<Set<String>>

    fun saveAvatarIds(
        userId: UUID,
        language: LanguageName,
        conversationType: ConversationType,
        avatarIds: Collection<String>,
        lastAccessedAt: Instant,
    ): Mono<Void>
}