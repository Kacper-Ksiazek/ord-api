package com.ord.features.game.variants.conversation_round.dto.api_responses

import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import java.util.UUID

/** What the learner sees. The expected answer stays on the server until the card is checked. */
data class ConversationRoundCard(
    val id: UUID,
    val key: String,
    val type: ConversationRoundCardType,
    val sentence: String,
    val phrase: String?,
    val hint: String?
)

fun ConversationRoundStoredCard.toConversationRoundCard() = ConversationRoundCard(
    id = id,
    key = key,
    type = type,
    sentence = sentence,
    phrase = phrase,
    hint = hint
)
