package com.ord.features.game.variants.conversation_round.dto.api_requests

import jakarta.validation.constraints.Pattern
import java.util.UUID

/** The answers are not sent again: the results stored by check-answer decide the score. */
data class FinishConversationRoundRequest(
    val gameId: UUID,

    @field:Pattern(
        regexp = """^\d{2}:\d{2}:\d{2}$""",
        message = "Duration must be in format hh:mm:ss"
    )
    val duration: String
)
