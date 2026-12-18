package com.ord.config

import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameGrade
import kotlin.math.pow

/**
 * XP rewards and the level curve of the progress system.
 */
object ProgressConfig {
    object Xp {
        const val GAME_BASE = 50
        const val WORD_MASTERED = 20

        /** Adding words is deliberately worth nothing, so it cannot be farmed. */
        const val WORD_ADDED = 0

        fun gradeMultiplier(grade: GameGrade): Double = when (grade) {
            GameGrade.S -> 2.0
            GameGrade.A -> 1.5
            GameGrade.B -> 1.2
            GameGrade.C -> 1.0
            GameGrade.D -> 0.5
            GameGrade.NA -> 0.0
        }

        fun difficultyMultiplier(difficulty: GameDifficulty): Double = when (difficulty) {
            GameDifficulty.EASY -> 1.0
            GameDifficulty.MEDIUM -> 1.25
            GameDifficulty.HARD -> 1.5
        }
    }

    object Levels {
        private const val BASE_XP = 100.0
        private const val EXPONENT = 1.5

        /** Total XP needed to reach [level]. Level 1 starts at 0 XP. */
        fun xpRequiredFor(level: Int): Int = (BASE_XP * (level - 1).toDouble().pow(EXPONENT)).toInt()
    }

    /** Number of most recent days (including today) returned as the streak sparkline. */
    const val STREAK_WINDOW_DAYS = 14
}
