package com.ord.features.progress.model.dto

import com.ord.features.progress.model.enums.AchievementPeriod
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

@Schema(description = "Progress towards a daily or weekly goal")
data class AchievementProgress(
    @Schema(description = "Stable goal code, the client maps it to a title", example = "WORDS_ADDED_DAILY_10")
    val code: String,

    val period: AchievementPeriod,

    @Schema(description = "Progress in the current period, capped at the target", example = "7")
    val progress: Int,

    @Schema(description = "Value that unlocks the goal", example = "10")
    val target: Int,

    @Schema(description = "XP paid when the goal is unlocked", example = "30")
    val xpBonus: Int,

    @Schema(description = "When the goal was unlocked in the current period", nullable = true)
    val unlockedAt: Instant?,
)
