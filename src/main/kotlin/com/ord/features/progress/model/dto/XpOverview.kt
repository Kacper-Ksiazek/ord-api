package com.ord.features.progress.model.dto

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "Experience points and level")
data class XpOverview(
    @Schema(description = "All-time XP", example = "8420")
    val total: Int,

    @Schema(description = "XP earned today in the user's time zone", example = "180")
    val today: Int,

    @Schema(description = "Current level, starting at 1", example = "12")
    val level: Int,

    @Schema(description = "XP collected inside the current level", example = "640")
    val xpIntoLevel: Int,

    @Schema(description = "XP span of the current level", example = "1000")
    val xpForNextLevel: Int,
)
