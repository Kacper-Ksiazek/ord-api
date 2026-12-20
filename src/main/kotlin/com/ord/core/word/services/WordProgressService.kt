package com.ord.core.word.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.word.models.word_progress.WordProgressEntity
import com.ord.core.word.repositories.WordProgressWithWord
import com.ord.shared.services.UserResourceService
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.util.*

interface WordProgressService : UserResourceService<WordProgressEntity> {
    fun createInitialProgress(wordId: UUID, userId: UUID): Mono<WordProgressEntity>

    fun findByWordId(wordId: UUID, userId: UUID): Mono<WordProgressEntity>

    fun findAllByOrigins(
        origins: Set<String>,
        language: LanguageName,
        userId: UUID,
    ): Flux<WordProgressWithWord>
}
