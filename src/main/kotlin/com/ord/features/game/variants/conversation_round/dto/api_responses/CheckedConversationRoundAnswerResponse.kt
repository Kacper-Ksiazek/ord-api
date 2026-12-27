package com.ord.features.game.variants.conversation_round.dto.api_responses

import com.ord.features.game.variants.shared.enums.WordAnswerScore
import java.util.UUID

data class CheckedConversationRoundAnswerResponse(
    val cardId: UUID,
    val score: WordAnswerScore,
    val correctAnswer: String,
    val feedback: String?
)
