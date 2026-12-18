package com.ord.features.progress.model

import com.ord.config.ProgressConfig
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameGrade
import kotlin.math.roundToInt

/** XP for a completed game: base x grade multiplier x difficulty multiplier. */
fun gameXp(grade: GameGrade, difficulty: GameDifficulty): Int {
    return (
        ProgressConfig.Xp.GAME_BASE *
            ProgressConfig.Xp.gradeMultiplier(grade) *
            ProgressConfig.Xp.difficultyMultiplier(difficulty)
        ).roundToInt()
}
