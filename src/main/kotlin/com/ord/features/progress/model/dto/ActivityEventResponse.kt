package com.ord.features.progress.model.dto

import com.ord.features.progress.model.enums.ActivityEventKind
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

@Schema(description = "One item of the activity feed")
data class ActivityEventResponse(
    @Schema(description = "Event id. Words added on the same day are grouped into a single item")
    val id: String,

    val kind: ActivityEventKind,

    @Schema(description = "XP paid for the event", example = "112")
    val xp: Int,

    @Schema(
        description = "Kind specific details. GAME_COMPLETED: gameType, grade, difficulty, accuracy, score. " +
            "WORD_MASTERED: wordId, sourceWord, reviews, days. WORD_ADDED: count, words (up to 3 latest). " +
            "ACHIEVEMENT_UNLOCKED: code, period, periodKey.",
    )
    val metadata: Map<String, Any?>,

    val at: Instant,
)
