package com.ord.core.word.services.impl

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.word.models.word_progress.WordProgressEntity
import com.ord.core.word.models.word_progress.WordProgressMapper
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.core.word.repositories.WordProgressWithWord
import com.ord.core.word.services.WordProgressService
import com.ord.exceptions.REST.NotFoundException
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.util.*

@Service
class WordProgressServiceImpl(
    private val wordProgressRepository: WordProgressRepository,
    private val wordProgressMapper: WordProgressMapper,
) : WordProgressService {
    override val repository: WordProgressRepository = wordProgressRepository

    override fun createInitialProgress(wordId: UUID, userId: UUID): Mono<WordProgressEntity> {
        return wordProgressRepository.save(wordProgressMapper.toInitialEntity(wordId, userId))
    }

    override fun findByWordId(wordId: UUID, userId: UUID): Mono<WordProgressEntity> {
        return wordProgressRepository.findByWordIdAndUserId(wordId, userId)
            .switchIfEmpty(Mono.error(NotFoundException("Progress for word $wordId not found")))
    }

    override fun findAllByOrigins(
        origins: Set<String>,
        language: LanguageName,
        userId: UUID,
    ): Flux<WordProgressWithWord> {
        return wordProgressRepository.findAllByOriginsAndUserId(
            origins = origins,
            language = language,
            userId = userId,
        )
    }
}
