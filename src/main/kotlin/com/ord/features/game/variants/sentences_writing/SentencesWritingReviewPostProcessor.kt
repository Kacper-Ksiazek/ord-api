package com.ord.features.game.variants.sentences_writing

import com.ord.features.game.variants.sentences_writing.ai.dto.review.AIReviewedSingleTopic
import com.ord.features.game.variants.sentences_writing.ai.dto.review.SentencesWritingEvaluationCriteria
import com.ord.shared.domain.dto.ScoringCriteria

/**
 * Normalizes AI review output with deterministic checks so nonsense answers and
 * invalid suggestions cannot reach the client unchanged.
 */
object SentencesWritingReviewPostProcessor {
    private const val INCOHERENT_MAX_CRITERION_SCORE = 2

    fun normalize(
        review: AIReviewedSingleTopic,
        requiredWord: String,
        userAnswer: String,
    ): AIReviewedSingleTopic {
        val criteria = normalizeCriteria(review.evaluationCriteria, requiredWord, userAnswer)
        val suggested = normalizeSuggestedAnswer(
            suggested = review.suggestedCorrectAnswer,
            requiredWord = requiredWord,
        )

        return review.copy(
            evaluationCriteria = criteria,
            suggestedCorrectAnswer = suggested,
        )
    }

    private fun normalizeCriteria(
        criteria: SentencesWritingEvaluationCriteria,
        requiredWord: String,
        userAnswer: String,
    ): SentencesWritingEvaluationCriteria {
        val wordPresent = SentencesWritingRequiredWordMatcher.containsRequiredWord(userAnswer, requiredWord)

        var correctWordUsage = criteria.correctWordUsage
        if (!wordPresent && correctWordUsage.score != 0) {
            correctWordUsage = ScoringCriteria(
                score = 0,
                comment = criteria.correctWordUsage.comment
                    ?: "The required word is missing from your sentence.",
            )
        }

        val incoherent = criteria.vocabulary.score <= INCOHERENT_MAX_CRITERION_SCORE &&
            criteria.answerLength.score <= INCOHERENT_MAX_CRITERION_SCORE

        val fitsTopic = criteria.fitsTopic &&
            correctWordUsage.score > 0 &&
            !incoherent

        return criteria.copy(
            fitsTopic = fitsTopic,
            correctWordUsage = correctWordUsage,
        )
    }

    private fun normalizeSuggestedAnswer(
        suggested: String?,
        requiredWord: String,
    ): String? {
        if (suggested.isNullOrBlank()) {
            return null
        }

        if (SentencesWritingRequiredWordMatcher.containsRequiredWord(suggested, requiredWord)) {
            return suggested
        }

        return fallbackSuggestedAnswer(requiredWord)
    }

    private fun fallbackSuggestedAnswer(requiredWord: String): String =
        "I bought a $requiredWord item myself because it was practical, fit my budget, and matched what I needed."
}