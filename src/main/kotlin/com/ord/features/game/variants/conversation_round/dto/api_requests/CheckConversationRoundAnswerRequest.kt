package com.ord.features.game.variants.conversation_round.dto.api_requests

import jakarta.validation.constraints.Size
import java.util.UUID

/** @property answer Blank means "show the answer": the card counts as incorrect. */
data class CheckConversationRoundAnswerRequest(
    val gameId: UUID,

    val cardId: UUID,

    @field:Size(max = 1000, message = "Answer must be at most 1000 characters")
    val answer: String
)
