package com.ord.core.word.repositories

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.word.models.word_progress.WordProgressEntity
import reactor.core.publisher.Flux
import java.util.*

interface WordProgressRepositoryCustomMethods {
    fun findAllByOriginsAndUserId(
        origins: Set<String>,
        language: LanguageName,
        userId: UUID,
    ): Flux<WordProgressWithWord>
}

data class WordProgressWithWord(
    val progress: WordProgressEntity,
    val sourceWord: String,
)
