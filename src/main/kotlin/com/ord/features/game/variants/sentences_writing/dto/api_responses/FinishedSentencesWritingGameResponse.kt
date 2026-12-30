package com.ord.features.game.variants.sentences_writing.dto.api_responses

import com.ord.features.game.variants.sentences_writing.ai.dto.review.SentencesWritingEvaluationCriteria
import com.ord.features.game.variants.shared.dto.api_responses.FinishedGameResponse
import java.util.UUID

data class SentencesWritingScoreBreakdown(
    /** Points from the length criterion (35% weight); sums with the other fields to [ReviewedSentencesWritingSingleTopic.score]. */
    val answerLengthPoints: Int,
    val vocabularyPoints: Int,
    val correctWordUsagePoints: Int,
)

data class ReviewedSentencesWritingSingleTopic(
    val id: UUID,
    val word: String,
    val topic: String,
    val score: Int,
    val maxScore: Int,
    val suggestedCorrectAnswer: String?,
    val evaluationCriteria: SentencesWritingEvaluationCriteria,
    val scoreBreakdown: SentencesWritingScoreBreakdown,
)

typealias FinishedSentencesWritingGameResponse = FinishedGameResponse<Set<ReviewedSentencesWritingSingleTopic>>