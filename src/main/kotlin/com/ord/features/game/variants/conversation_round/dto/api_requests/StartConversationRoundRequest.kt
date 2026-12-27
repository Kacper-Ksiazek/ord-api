package com.ord.features.game.variants.conversation_round.dto.api_requests

import jakarta.validation.constraints.Size
import java.util.UUID

/**
 * @property completedCardKeys Cards answered correctly before. They are never returned.
 * @property missedCardKeys Cards missed before. They are returned first.
 */
data class StartConversationRoundRequest(
    val conversationId: UUID,

    @field:Size(max = 1000, message = "At most 1000 completed card keys are allowed")
    val completedCardKeys: Set<String>,

    @field:Size(max = 1000, message = "At most 1000 missed card keys are allowed")
    val missedCardKeys: Set<String>
)
