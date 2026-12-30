package com.ord.features.game.variants.sentences_writing

import com.ord.features.game.variants.sentences_writing.ai.dto.review.AIReviewedSingleTopic
import com.ord.features.game.variants.sentences_writing.ai.dto.review.SentencesWritingEvaluationCriteria
import com.ord.shared.domain.dto.ScoringCriteria
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.util.UUID

@DisplayName("Sentences writing review evaluation")
class SentencesWritingReviewEvaluationTest {
    private val topicId = UUID.fromString("5f6f3295-476c-4c10-a2b5-78a695070121")

    private fun aiReview(
        fitsTopic: Boolean,
        vocabulary: Int,
        length: Int,
        wordUsage: Int,
        suggested: String,
    ) = AIReviewedSingleTopic(
        topicId = topicId,
        evaluationCriteria = SentencesWritingEvaluationCriteria(
            fitsTopic = fitsTopic,
            vocabulary = ScoringCriteria(vocabulary, "vocabulary"),
            answerLength = ScoringCriteria(length, "length"),
            correctWordUsage = ScoringCriteria(wordUsage, "word"),
        ),
        suggestedCorrectAnswer = suggested,
    )

    @Nested
    @DisplayName("Required word matcher")
    inner class Matcher {
        @Test
        fun `finds hyphenated word as its own token`() {
            SentencesWritingRequiredWordMatcher.containsRequiredWord(
                "The banana paid-for yesterday are flying purple yesterday.",
                "paid-for",
            ) shouldBe true
        }

        @Test
        fun `rejects substring inside another word`() {
            SentencesWritingRequiredWordMatcher.containsRequiredWord("I ate pineapple", "apple") shouldBe false
        }

        @Test
        fun `finds multi-word phrase with flexible spacing`() {
            SentencesWritingRequiredWordMatcher.containsRequiredWord(
                "She attends vocational  school nearby.",
                "vocational school",
            ) shouldBe true
        }

        @Test
        fun `accepts inflected forms of the target word`() {
            SentencesWritingRequiredWordMatcher.containsRequiredWord(
                "It clearly infringed on our trust and personal boundaries.",
                "infringe",
            ) shouldBe true
        }
    }

    @Nested
    @DisplayName("Mocked AI stub (BUG-07 production payload)")
    inner class MockedAiStub {
        @Test
        fun `dynamic stub replays production-like BAD review for nonsense answer`() {
            val prompt = """
                Answers:
                [
                Topic ID: $topicId.
                - theme: Write about something you bought yourself and why you chose it.
                - word: paid-for
                - user's answer: The banana paid-for yesterday are flying purple yesterday.
                ]
            """.trimIndent()

            val blocks = com.ord.stubs.ai.AIPromptParsingUtils.parseSentencesWritingAnswerBlocks(prompt)
            blocks.single().userAnswer shouldContain "flying purple"
        }
    }

    @Nested
    @DisplayName("Post-processor (BUG-07 nonsense sentence)")
    inner class PostProcessor {
        @Test
        fun `overrides fitsTopic when AI was too lenient on nonsense`() {
            val normalized = SentencesWritingReviewPostProcessor.normalize(
                review = aiReview(
                    fitsTopic = true,
                    vocabulary = 1,
                    length = 1,
                    wordUsage = 0,
                    suggested = "I bought a new backpack because it was durable, reasonably priced, and large enough.",
                ),
                requiredWord = "paid-for",
                userAnswer = "The banana paid-for yesterday are flying purple yesterday.",
            )

            normalized.evaluationCriteria.fitsTopic shouldBe false
            normalized.evaluationCriteria.correctWordUsage.score shouldBe 0
            normalized.suggestedCorrectAnswer!!.shouldContain("paid-for")
        }

        @Test
        fun `forces missing-word detection even if AI awarded usage points`() {
            val normalized = SentencesWritingReviewPostProcessor.normalize(
                review = aiReview(
                    fitsTopic = true,
                    vocabulary = 6,
                    length = 6,
                    wordUsage = 5,
                    suggested = "Example without target.",
                ),
                requiredWord = "transient",
                userAnswer = "Changes happen quickly in spring.",
            )

            normalized.evaluationCriteria.correctWordUsage.score shouldBe 0
            normalized.evaluationCriteria.fitsTopic shouldBe false
        }
    }

    @Nested
    @DisplayName("Scoring")
    inner class Scoring {
        @Test
        fun `distributes game max score across topics with remainder`() {
            SentencesWritingScoring.distributeMaxScorePerTopic(3) shouldBe listOf(434, 433, 433)
        }

        @Test
        fun `gated answers earn zero with zero breakdown`() {
            val result = SentencesWritingScoring.computeForTopic(
                criteria = SentencesWritingEvaluationCriteria(
                    fitsTopic = false,
                    vocabulary = ScoringCriteria(1),
                    answerLength = ScoringCriteria(1),
                    correctWordUsage = ScoringCriteria(0),
                ),
                maxScoreForTopic = 434,
            )

            result.score shouldBe 0
            result.breakdown.answerLengthPoints shouldBe 0
            result.breakdown.vocabularyPoints shouldBe 0
            result.breakdown.correctWordUsagePoints shouldBe 0
        }

        @Test
        fun `breakdown points sum to topic score for qualifying answers`() {
            val criteria = SentencesWritingEvaluationCriteria(
                fitsTopic = true,
                vocabulary = ScoringCriteria(8),
                answerLength = ScoringCriteria(8),
                correctWordUsage = ScoringCriteria(8),
            )

            val result = SentencesWritingScoring.computeForTopic(criteria, maxScoreForTopic = 434)

            val breakdownSum = result.breakdown.answerLengthPoints +
                result.breakdown.vocabularyPoints +
                result.breakdown.correctWordUsagePoints

            breakdownSum shouldBe result.score
        }
    }
}