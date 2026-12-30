package com.ord.features.game.variants.conversation_round.dto.api_responses

import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import java.util.UUID

data class ReviewedConversationRoundCard(
    val cardId: UUID,
    val key: String,
    val type: ConversationRoundCardType,
    val score: WordAnswerScore
)
