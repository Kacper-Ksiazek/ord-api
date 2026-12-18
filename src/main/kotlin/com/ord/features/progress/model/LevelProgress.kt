package com.ord.features.progress.model

import com.ord.config.ProgressConfig

data class LevelProgress(
    val level: Int,
    val xpIntoLevel: Int,
    val xpForNextLevel: Int,
) {
    companion object {
        fun fromTotalXp(totalXp: Int): LevelProgress {
            var level = 1
            while (ProgressConfig.Levels.xpRequiredFor(level + 1) <= totalXp) {
                level++
            }
            val levelStart = ProgressConfig.Levels.xpRequiredFor(level)
            return LevelProgress(
                level = level,
                xpIntoLevel = totalXp - levelStart,
                xpForNextLevel = ProgressConfig.Levels.xpRequiredFor(level + 1) - levelStart,
            )
        }
    }
}
