package com.ord.features.game.variants.conversation_round.dto.api_responses

import java.util.UUID

data class StartedConversationRoundResponse(
    val gameId: UUID,
    val instruction: List<ConversationRoundCard>
)
