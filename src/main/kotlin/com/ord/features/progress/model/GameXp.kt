package com.ord.features.progress.model

import com.ord.config.ProgressConfig
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameGrade
import kotlin.math.roundToInt

/**
 * XP for a completed game: base x grade multiplier x difficulty multiplier.
 * A game with no points at all pays nothing, otherwise starting and finishing empty games would farm XP.
 */
fun gameXp(grade: GameGrade, difficulty: GameDifficulty, score: Int): Int {
    if (score <= 0) return 0

    return (
        ProgressConfig.Xp.GAME_BASE *
            ProgressConfig.Xp.gradeMultiplier(grade) *
            ProgressConfig.Xp.difficultyMultiplier(difficulty)
        ).roundToInt()
}
