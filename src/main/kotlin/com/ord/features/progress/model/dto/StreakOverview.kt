package com.ord.features.progress.model.dto

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "Consecutive days with earned XP")
data class StreakOverview(
    @Schema(description = "Current streak in days", example = "9")
    val current: Int,

    @Schema(description = "Longest streak ever, in days", example = "21")
    val longest: Int,

    @Schema(description = "Whether the user already earned XP today", example = "true")
    val activeToday: Boolean,

    @Schema(description = "XP per local day for the last 14 days, oldest first, today last")
    val lastDays: List<StreakDay>,
)

@Schema(description = "XP earned on a single local day")
data class StreakDay(
    @Schema(description = "Local date", example = "2026-11-28")
    val date: String,

    @Schema(description = "XP earned that day", example = "140")
    val xp: Int,
)
