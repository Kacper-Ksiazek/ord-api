package com.ord.features.progress.model.dto

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "How the user's words are spread over mastery levels")
data class MasteryOverview(
    @Schema(description = "Number of words per mastery level; index = level 0..5")
    val distribution: List<Int>,

    @Schema(description = "Words due for review until the end of today (user's time zone)", example = "18")
    val dueToday: Int,

    @Schema(description = "Words at the top mastery level", example = "96")
    val masteredTotal: Int,

    @Schema(description = "Words mastered during the current week", example = "7")
    val masteredThisWeek: Int,
)
