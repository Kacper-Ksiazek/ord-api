package com.ord.core.word.models.word_progress

import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

@Schema(description = "Spaced repetition progress of an active word")
data class WordProgressDTO(
    @Schema(description = "Mastery level, 0 (new) to 5 (mastered)", example = "2", minimum = "0", maximum = "5")
    val masteryLevel: Int,

    @Schema(description = "Whether the word reached the top mastery level", example = "false")
    val isMastered: Boolean,

    @Schema(description = "Whether the word is due for review right now", example = "true")
    val isDue: Boolean,

    @Schema(description = "Number of correct answers", example = "4")
    val correctCount: Int,

    @Schema(description = "Number of incorrect answers", example = "2")
    val incorrectCount: Int,

    @Schema(description = "Timestamp of the last review", nullable = true)
    val lastReviewedAt: Instant?,

    @Schema(description = "Timestamp when the word becomes due for review")
    val nextReviewAt: Instant,

    @Schema(description = "Timestamp when the word reached the top mastery level", nullable = true)
    val masteredAt: Instant?,
) {
    companion object {
        fun fromEntity(entity: WordProgressEntity, now: Instant = Instant.now()): WordProgressDTO {
            return WordProgressDTO(
                masteryLevel = entity.masteryLevel,
                isMastered = entity.isMastered(),
                isDue = entity.needsReview(now),
                correctCount = entity.correctCount,
                incorrectCount = entity.incorrectCount,
                lastReviewedAt = entity.lastReviewedAt,
                nextReviewAt = entity.nextReviewAt,
                masteredAt = entity.masteredAt,
            )
        }
    }
}
