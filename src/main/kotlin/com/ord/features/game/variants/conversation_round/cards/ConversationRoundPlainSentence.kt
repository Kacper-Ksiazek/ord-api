package com.ord.features.game.variants.conversation_round.cards

import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import java.util.UUID

/** A sentence of the learner without known mistakes. */
data class ConversationRoundPlainSentence(
    val messageId: UUID,
    val sentence: String
) {
    val key: String
        get() = conversationRoundCardKey(ConversationRoundCardType.SAY_IT_BETTER, messageId, sentence)
}
