package com.ord.features.game.services.impl

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.word.models.word_progress.WordReviewResult
import com.ord.core.word.models.word_progress.applyReview
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.core.word.services.WordProgressService
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.services.GameReviewService
import com.ord.features.game.variants.shared.dto.api_requests.helpers.WordUserAnswer
import com.ord.features.game.variants.shared.dto.api_responses.helpers.IdentifiableReviewedWordAnswer
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import com.ord.features.progress.service.ProgressService
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*

@Service
class GameReviewServiceImpl(
    private val wordProgressRepository: WordProgressRepository,
    private val wordProgressService: WordProgressService,
    private val progressService: ProgressService,
) : GameReviewService {
    override fun reviewUserAnswers(
        expectedAnswers: Map<UUID, String>,
        userAnswers: Set<WordUserAnswer>,
        difficulty: GameDifficulty,
    ): Set<IdentifiableReviewedWordAnswer> {
        return expectedAnswers.entries.map { (questionId, expectedAnswer) ->
            val userAnswer = userAnswers.find { it.id == questionId }
            val score = WordAnswerScore.Companion.reviewUserAnswer(
                difficulty = difficulty,
                expectedAnswer = expectedAnswer,
                userAnswer = userAnswer?.answer,
            )
            IdentifiableReviewedWordAnswer(
                id = questionId,
                expectedAnswer = expectedAnswer,
                userAnswer = userAnswer?.answer,
                score = score,
            )
        }.toSet()
    }

    override fun updateDBPointsForManyWords(
        userId: UUID,
        language: LanguageName,
        ratedWords: Map<String, WordAnswerScore>,
    ): Mono<Void> {
        val now = Instant.now()

        return wordProgressService.findAllByOrigins(
            origins = ratedWords.keys,
            language = language,
            userId = userId,
        )
            .map { item ->
                val score = ratedWords[item.sourceWord] ?: WordAnswerScore.INCORRECT
                ReviewedWord(
                    sourceWord = item.sourceWord,
                    result = applyReview(item.progress, score, now),
                )
            }
            .collectList()
            .flatMap { reviewed ->
                wordProgressRepository
                    .saveAll(reviewed.map { it.result.progress })
                    .then(
                        Flux.fromIterable(reviewed.filter { it.result.justMastered })
                            .concatMap { recordMastered(it, userId, language, now) }
                            .then(),
                    )
            }
    }

    private fun recordMastered(
        reviewed: ReviewedWord,
        userId: UUID,
        language: LanguageName,
        now: Instant,
    ): Mono<Void> {
        val progress = reviewed.result.progress
        return progressService.recordWordMastered(
            wordId = progress.wordId,
            userId = userId,
            language = language,
            sourceWord = reviewed.sourceWord,
            reviews = progress.correctCount + progress.incorrectCount,
            days = ChronoUnit.DAYS.between(progress.createdAt, now),
        )
    }

    private data class ReviewedWord(
        val sourceWord: String,
        val result: WordReviewResult,
    )
}
