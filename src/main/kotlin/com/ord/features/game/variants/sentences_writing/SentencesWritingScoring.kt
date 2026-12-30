package com.ord.features.game.variants.sentences_writing

import com.ord.config.GamesConfig
import com.ord.features.game.variants.sentences_writing.ai.dto.review.AIReviewedSentencesWritingGame
import com.ord.features.game.variants.sentences_writing.ai.dto.review.SentencesWritingEvaluationCriteria
import com.ord.features.game.variants.sentences_writing.dto.api_responses.SentencesWritingScoreBreakdown
import java.util.UUID

object SentencesWritingScoring {
    private val weights = GamesConfig.GameScoring.ModulesWeights.SentencesWriting

    fun distributeMaxScorePerTopic(topicCount: Int): List<Int> {
        val gameMax = GamesConfig.GameScoring.MaxScore.SENTENCES_WRITING
        require(topicCount > 0) { "topicCount must be positive" }

        val base = gameMax / topicCount
        val remainder = gameMax % topicCount
        return List(topicCount) { index ->
            base + if (index < remainder) 1 else 0
        }
    }

    fun computeForGame(
        aiReviewedGame: AIReviewedSentencesWritingGame,
    ): SentencesWritingComputedScoring {
        val maxScores = distributeMaxScorePerTopic(aiReviewedGame.size)
        val maxByTopicId = aiReviewedGame.mapIndexed { index, topic -> topic.topicId to maxScores[index] }.toMap()

        val perTopic = aiReviewedGame.associate { reviewed ->
            val maxForTopic = maxByTopicId.getValue(reviewed.topicId)
            reviewed.topicId to computeForTopic(reviewed.evaluationCriteria, maxForTopic)
        }

        val totalScore = perTopic.values.sumOf { it.score }
        val maxScorePerTopic = maxScores.maxOrNull() ?: 0

        return SentencesWritingComputedScoring(
            totalScore = totalScore,
            maxScorePerTopic = maxScorePerTopic,
            perTopicMaxScore = maxByTopicId,
            perTopic = perTopic,
        )
    }

    fun computeForTopic(
        criteria: SentencesWritingEvaluationCriteria,
        maxScoreForTopic: Int,
    ): TopicScoreResult {
        if (!qualifiesForPoints(criteria)) {
            return TopicScoreResult(
                score = 0,
                breakdown = SentencesWritingScoreBreakdown(
                    answerLengthPoints = 0,
                    vocabularyPoints = 0,
                    correctWordUsagePoints = 0,
                ),
            )
        }

        val lengthPoints = weightedPoints(criteria.answerLength.score, weights.ANSWER_LENGTH, maxScoreForTopic)
        val vocabularyPoints = weightedPoints(criteria.vocabulary.score, weights.VOCABULARY, maxScoreForTopic)
        val wordUsagePoints = weightedPoints(criteria.correctWordUsage.score, weights.CORRECT_WORD_USAGE, maxScoreForTopic)

        val rawSum = lengthPoints + vocabularyPoints + wordUsagePoints
        val totalRating = weights.ANSWER_LENGTH.value / 100.0 * criteria.answerLength.score / 10.0 +
            weights.VOCABULARY.value / 100.0 * criteria.vocabulary.score / 10.0 +
            weights.CORRECT_WORD_USAGE.value / 100.0 * criteria.correctWordUsage.score / 10.0
        val score = (totalRating * maxScoreForTopic).toInt()

        val roundingDrift = score - rawSum
        val adjustedVocabulary = vocabularyPoints + roundingDrift

        return TopicScoreResult(
            score = score,
            breakdown = SentencesWritingScoreBreakdown(
                answerLengthPoints = lengthPoints,
                vocabularyPoints = adjustedVocabulary,
                correctWordUsagePoints = wordUsagePoints,
            ),
        )
    }

    private fun qualifiesForPoints(criteria: SentencesWritingEvaluationCriteria): Boolean =
        criteria.fitsTopic && criteria.correctWordUsage.score > 0

    private fun weightedPoints(criterionScore: Int, weight: com.ord.shared.utils.data_classes.Percentage, maxScore: Int): Int =
        (weight.value / 100.0 * (criterionScore / 10.0) * maxScore).toInt()
}

data class TopicScoreResult(
    val score: Int,
    val breakdown: SentencesWritingScoreBreakdown,
)

data class SentencesWritingComputedScoring(
    val totalScore: Int,
    /** Largest per-topic cap (for backward-compatible display where a single number is shown). */
    val maxScorePerTopic: Int,
    val perTopicMaxScore: Map<UUID, Int>,
    val perTopic: Map<UUID, TopicScoreResult>,
)