package com.ord.features.progress.model.enums

import com.ord.shared.annotations.ExportToOpenAPI

@ExportToOpenAPI
enum class ActivityEventKind {
    GAME_COMPLETED,
    WORD_ADDED,
    WORD_MASTERED,
    ACHIEVEMENT_UNLOCKED,
}
