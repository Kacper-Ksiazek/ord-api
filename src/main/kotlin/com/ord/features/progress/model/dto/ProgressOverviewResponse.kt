package com.ord.features.progress.model.dto

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "XP, streak, word mastery and daily/weekly goals for the user's selected learning language")
data class ProgressOverviewResponse(
    val xp: XpOverview,
    val streak: StreakOverview,
    val mastery: MasteryOverview,

    @Schema(description = "Current day and week goals with their progress")
    val achievements: List<AchievementProgress>,
)
