package com.ord.features.game.variants.sentences_writing

import com.ord.config.GamesConfig
import com.ord.features.game.variants.sentences_writing.ai.dto.review.SentencesWritingEvaluationCriteria
import com.ord.shared.domain.dto.ScoringCriteria
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Replays **main-branch** review/scoring behaviour (no post-processor, integer division for caps)
 * against a **mocked** AI payload matching production BUG-07.
 */
@DisplayName("BEFORE (main): mocked BUG-07 AI response without post-processor")
class SentencesWritingReviewLegacyBehaviorTest {
  private val mockedAiCriteria = SentencesWritingEvaluationCriteria(
    fitsTopic = true,
    vocabulary = ScoringCriteria(1, "The sentence is incoherent."),
    answerLength = ScoringCriteria(1, "Too short."),
    correctWordUsage = ScoringCriteria(0, "'Paid-for' is used incorrectly."),
  )

  @Test
  fun `exposed inconsistent client payload — fitsTopic true while score is zero`() {
    val topicCount = 3
    val maxPerTopic = GamesConfig.GameScoring.MaxScore.SENTENCES_WRITING / topicCount

    val legacyScore = legacyTopicScore(mockedAiCriteria, maxPerTopic)

    mockedAiCriteria.fitsTopic shouldBe true
    legacyScore shouldBe 0
    maxPerTopic shouldBe 433
    (maxPerTopic * topicCount) shouldBe 1299
  }

  private fun legacyTopicScore(criteria: SentencesWritingEvaluationCriteria, maxScoringPerTopic: Int): Int {
    if (!criteria.fitsTopic || criteria.correctWordUsage.score == 0) {
      return 0
    }
    val weights = GamesConfig.GameScoring.ModulesWeights.SentencesWriting
    val totalRating =
      weights.ANSWER_LENGTH.value / 100.0 * criteria.answerLength.score / 10.0 +
        weights.VOCABULARY.value / 100.0 * criteria.vocabulary.score / 10.0 +
        weights.CORRECT_WORD_USAGE.value / 100.0 * criteria.correctWordUsage.score / 10.0
    return (totalRating * maxScoringPerTopic).toInt()
  }
}