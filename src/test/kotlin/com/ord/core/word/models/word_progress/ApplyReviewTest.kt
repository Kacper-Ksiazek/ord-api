package com.ord.core.word.models.word_progress

import com.ord.config.GamesConfig
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*

@DisplayName("applyReview")
class ApplyReviewTest {
    private val now = Instant.parse("2026-11-28T10:00:00Z")

    private fun progress(
        level: Int,
        nextReviewAt: Instant = now.minusSeconds(60),
        masteredAt: Instant? = null,
    ) = WordProgressEntity(
        wordId = UUID.randomUUID(),
        userId = UUID.randomUUID(),
        masteryLevel = level,
        nextReviewAt = nextReviewAt,
        masteredAt = masteredAt,
    )

    @Nested
    @DisplayName("word is due")
    inner class Due {
        @Test
        fun `correct answer raises the level and schedules the next review`() {
            val progress = progress(level = 2)

            val result = applyReview(progress, WordAnswerScore.CORRECT, now)

            progress.masteryLevel shouldBe 3
            progress.correctCount shouldBe 1
            progress.incorrectCount shouldBe 0
            progress.lastReviewedAt shouldBe now
            progress.nextReviewAt shouldBe now.plus(7, ChronoUnit.DAYS)
            result.justMastered shouldBe false
        }

        @Test
        fun `half correct answer keeps the level and reschedules the review`() {
            val progress = progress(level = 3)

            applyReview(progress, WordAnswerScore.HALF_CORRECT, now)

            progress.masteryLevel shouldBe 3
            progress.correctCount shouldBe 1
            progress.nextReviewAt shouldBe now.plus(7, ChronoUnit.DAYS)
        }

        @Test
        fun `incorrect answer drops two levels and makes the word due again`() {
            val progress = progress(level = 3)

            applyReview(progress, WordAnswerScore.INCORRECT, now)

            progress.masteryLevel shouldBe 1
            progress.incorrectCount shouldBe 1
            progress.nextReviewAt shouldBe now
        }

        @Test
        fun `level never drops below zero`() {
            val progress = progress(level = 1)

            applyReview(progress, WordAnswerScore.INCORRECT, now)

            progress.masteryLevel shouldBe 0
        }

        @Test
        fun `reaching the top level masters the word`() {
            val progress = progress(level = GamesConfig.WordMastery.MAX_LEVEL - 1)

            val result = applyReview(progress, WordAnswerScore.CORRECT, now)

            progress.masteryLevel shouldBe GamesConfig.WordMastery.MAX_LEVEL
            progress.masteredAt shouldBe now
            result.justMastered shouldBe true
        }

        @Test
        fun `a mastered word stays mastered and is not reported as just mastered again`() {
            val masteredAt = now.minus(10, ChronoUnit.DAYS)
            val progress = progress(level = GamesConfig.WordMastery.MAX_LEVEL, masteredAt = masteredAt)

            val result = applyReview(progress, WordAnswerScore.CORRECT, now)

            progress.masteryLevel shouldBe GamesConfig.WordMastery.MAX_LEVEL
            progress.masteredAt shouldBe masteredAt
            result.justMastered shouldBe false
        }

        @Test
        fun `losing mastery clears masteredAt`() {
            val progress = progress(level = GamesConfig.WordMastery.MAX_LEVEL, masteredAt = now.minusSeconds(1))

            applyReview(progress, WordAnswerScore.INCORRECT, now)

            progress.masteryLevel shouldBe 3
            progress.masteredAt.shouldBeNull()
        }
    }

    @Nested
    @DisplayName("word is not due")
    inner class NotDue {
        private val notDueYet = Instant.parse("2026-11-30T10:00:00Z")

        @Test
        fun `correct answer only updates counters, so a word cannot be ground to mastered`() {
            val progress = progress(level = 2, nextReviewAt = notDueYet)

            applyReview(progress, WordAnswerScore.CORRECT, now)

            progress.masteryLevel shouldBe 2
            progress.correctCount shouldBe 1
            progress.nextReviewAt shouldBe notDueYet
            progress.lastReviewedAt.shouldNotBeNull()
        }

        @Test
        fun `incorrect answer still drops the level`() {
            val progress = progress(level = 4, nextReviewAt = notDueYet)

            applyReview(progress, WordAnswerScore.INCORRECT, now)

            progress.masteryLevel shouldBe 2
            progress.nextReviewAt shouldBe now
        }
    }
}
