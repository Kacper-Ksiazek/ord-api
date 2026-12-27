package com.ord.features.game.model.ongoing_game.json

import com.ord.features.game.variants.shared.enums.WordAnswerScore

data class ConversationRoundCardResult(
    val score: WordAnswerScore,
    val feedback: String? = null
)
