package com.ord.core.word.models.word_progress

import com.ord.config.GamesConfig
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Applies one reviewed answer to [progress] (Leitner levels 0-5).
 *
 * | Answer       | Word is due                              | Word is not due |
 * |--------------|------------------------------------------|-----------------|
 * | CORRECT      | level + 1                                | counters only   |
 * | HALF_CORRECT | same level, reschedule next review       | counters only   |
 * | INCORRECT    | level - 2 (min 0), due again right away  | same            |
 *
 * A level only goes up when the word is due, so a word cannot be ground to "mastered" within an hour.
 * Mutates and returns [progress]; [WordReviewResult.justMastered] is true when this answer reached the top level.
 */
fun applyReview(
    progress: WordProgressEntity,
    score: WordAnswerScore,
    now: Instant = Instant.now(),
): WordReviewResult {
    val wasDue = progress.isDue(now)
    val levelBefore = progress.masteryLevel
    val wasMastered = progress.isMastered()

    when (score) {
        WordAnswerScore.CORRECT -> progress.correctCount++
        WordAnswerScore.HALF_CORRECT -> progress.correctCount++
        WordAnswerScore.INCORRECT -> progress.incorrectCount++
    }

    when {
        score == WordAnswerScore.INCORRECT -> {
            progress.masteryLevel = maxOf(levelBefore - GamesConfig.WordMastery.LEVELS_LOST_ON_INCORRECT, 0)
            progress.nextReviewAt = now
        }

        !wasDue -> Unit

        score == WordAnswerScore.CORRECT -> {
            progress.masteryLevel = minOf(levelBefore + 1, GamesConfig.WordMastery.MAX_LEVEL)
            progress.nextReviewAt = now.plus(intervalDaysFor(progress.masteryLevel), ChronoUnit.DAYS)
        }

        else -> progress.nextReviewAt = now.plus(intervalDaysFor(levelBefore), ChronoUnit.DAYS)
    }

    progress.masteredAt = when {
        !progress.isMastered() -> null
        wasMastered -> progress.masteredAt ?: now
        else -> now
    }
    progress.lastReviewedAt = now
    progress.updatedAt = now

    return WordReviewResult(
        progress = progress,
        justMastered = progress.isMastered() && !wasMastered,
    )
}

data class WordReviewResult(
    val progress: WordProgressEntity,
    val justMastered: Boolean,
)

private fun intervalDaysFor(level: Int): Long = GamesConfig.WordMastery.REVIEW_INTERVAL_DAYS[level].toLong()
