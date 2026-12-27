package com.ord.features.game.variants.shared.enums

import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.extensions.getNumberOfAllowedMistakes
import com.ord.shared.annotations.ExportToOpenAPI
import com.ord.shared.extensions.editDistanceTo
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min

/**
 * The points that can be assigned to an answer in a game.
 * These points are further used to compute the score of a game in percentage, therefore they cannot be negative.
 */
@ExportToOpenAPI
enum class WordAnswerScore(
    val wage: Double,
) {
    CORRECT(wage = 1.0),
    HALF_CORRECT(wage = 0.5),
    INCORRECT(wage = 0.0);

    companion object {
        /**
         * Scores the user answer by the number of mistakes (wrong, missing or extra letters) and the game difficulty.
         * Case and surrounding whitespace are ignored; a blank answer is always [INCORRECT].
         *
         * An answer is [HALF_CORRECT] only when fewer than half of the expected letters are mistaken. Otherwise
         * the allowed mistakes would accept unrelated answers to very short words, like "no" for "go".
         */
        fun reviewUserAnswer(
            userAnswer: String?,
            expectedAnswer: String,
            difficulty: GameDifficulty
        ): WordAnswerScore {
            if (userAnswer.isNullOrBlank()) {
                return INCORRECT
            }

            val expected = expectedAnswer.trim().lowercase()
            val mistakesCount = expected.editDistanceTo(userAnswer.trim().lowercase())

            return when {
                mistakesCount == 0 -> CORRECT
                mistakesCount * 2 >= expected.length -> INCORRECT
                mistakesCount <= difficulty.getNumberOfAllowedMistakes() -> HALF_CORRECT
                else -> INCORRECT
            }
        }

        fun fromDouble(@Min(0) @Max(1) accuracy: Double): WordAnswerScore {
            return when {
                accuracy >= 0.9 -> CORRECT
                accuracy >= 0.5 -> HALF_CORRECT
                else -> INCORRECT
            }
        }
    }
}