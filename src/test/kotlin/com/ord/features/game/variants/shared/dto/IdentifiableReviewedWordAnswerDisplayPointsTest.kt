package com.ord.features.game.variants.shared.dto

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.ord.config.GamesConfig
import com.ord.features.game.variants.shared.dto.api_responses.helpers.IdentifiableReviewedWordAnswer
import com.ord.features.game.variants.shared.dto.api_responses.helpers.calculatedWeightedModuleScore
import com.ord.features.game.variants.shared.dto.api_responses.helpers.withDisplayPoints
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import com.ord.features.game.variants.words_typing.dto.api_responses.FinishedWordsTypingGameResponse
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

@DisplayName("IdentifiableReviewedWordAnswer.withDisplayPoints")
class IdentifiableReviewedWordAnswerDisplayPointsTest {
    private val idCorrect = UUID.fromString("11111111-1111-1111-1111-111111111111")
    private val idHalf = UUID.fromString("22222222-2222-2222-2222-222222222222")
    private val idWrong = UUID.fromString("33333333-3333-3333-3333-333333333333")

    @Test
    fun `e2e contract - three answers match frontend mock totals`() {
        val reviewed = sampleThreeAnswerReview()
        val gameMax = GamesConfig.GameScoring.MaxScore.WORDS_TYPING
        val score = reviewed.calculatedWeightedModuleScore(gameMax)

        score shouldBe 300

        val withPoints = reviewed.withDisplayPoints(gameMax)
        withPoints.sumOf { it.pointsEarned!! } shouldBe score
        withPoints.sumOf { it.maxPoints!! } shouldBe gameMax

        val byId = withPoints.associateBy { it.id }
        byId[idCorrect]!!.pointsEarned shouldBe 200
        byId[idCorrect]!!.maxPoints shouldBe 200
        byId[idHalf]!!.pointsEarned shouldBe 100
        byId[idHalf]!!.maxPoints shouldBe 200
        byId[idWrong]!!.pointsEarned shouldBe 0
        byId[idWrong]!!.maxPoints shouldBe 200
    }

    @Test
    fun `every answer gets positive maxPoints and non-negative earned`() {
        val ids = List(8) { UUID.randomUUID() }
        val scores = listOf(
            WordAnswerScore.CORRECT,
            WordAnswerScore.CORRECT,
            WordAnswerScore.HALF_CORRECT,
            WordAnswerScore.HALF_CORRECT,
            WordAnswerScore.HALF_CORRECT,
            WordAnswerScore.HALF_CORRECT,
            WordAnswerScore.INCORRECT,
            WordAnswerScore.INCORRECT,
        )
        val reviewed = ids.zip(scores).map { (id, score) ->
            IdentifiableReviewedWordAnswer(
                id = id,
                expectedAnswer = "word-$id",
                userAnswer = "guess",
                score = score,
            )
        }.toSet()

        val gameMax = GamesConfig.GameScoring.MaxScore.WORDS_TYPING
        val target = reviewed.calculatedWeightedModuleScore(gameMax)
        val withPoints = reviewed.withDisplayPoints(gameMax)

        withPoints.all { it.maxPoints!! > 0 } shouldBe true
        withPoints.all { it.pointsEarned!! >= 0 } shouldBe true
        withPoints.sumOf { it.pointsEarned!! } shouldBe target
        withPoints.sumOf { it.maxPoints!! } shouldBe gameMax
    }

    @Test
    fun `writes BEFORE and AFTER finish JSON artifacts for the same reviewed answers`() {
        val reviewed = sampleThreeAnswerReview()
        val gameMax = GamesConfig.GameScoring.MaxScore.WORDS_TYPING
        val score = reviewed.calculatedWeightedModuleScore(gameMax)

        val before = FinishedWordsTypingGameResponse(
            score = score,
            maxScore = gameMax,
            reviewedAnswers = reviewed,
        )
        val after = FinishedWordsTypingGameResponse(
            score = score,
            maxScore = gameMax,
            reviewedAnswers = reviewed.withDisplayPoints(gameMax),
        )

        val mapper = ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT)

        val artifactsDir = Path.of("/opt/cursor/artifacts")
        Files.createDirectories(artifactsDir)
        mapper.writeValue(artifactsDir.resolve("words-typing-display-points-before.json").toFile(), before)
        mapper.writeValue(artifactsDir.resolve("words-typing-display-points-after.json").toFile(), after)

        after.reviewedAnswers.map { it.pointsEarned }.shouldContainExactlyInAnyOrder(200, 100, 0)
        before.reviewedAnswers.all { it.pointsEarned == null && it.maxPoints == null } shouldBe true
    }

    private fun sampleThreeAnswerReview(): Set<IdentifiableReviewedWordAnswer> =
        setOf(
            IdentifiableReviewedWordAnswer(
                id = idCorrect,
                expectedAnswer = "apple",
                userAnswer = "apple",
                score = WordAnswerScore.CORRECT,
            ),
            IdentifiableReviewedWordAnswer(
                id = idHalf,
                expectedAnswer = "banana",
                userAnswer = "banan",
                score = WordAnswerScore.HALF_CORRECT,
            ),
            IdentifiableReviewedWordAnswer(
                id = idWrong,
                expectedAnswer = "cherry",
                userAnswer = "wrong",
                score = WordAnswerScore.INCORRECT,
            ),
        )
}