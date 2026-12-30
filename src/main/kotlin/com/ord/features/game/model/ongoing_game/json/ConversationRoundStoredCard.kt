package com.ord.features.game.model.ongoing_game.json

import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import java.util.UUID

/**
 * @property key Identifies the same card in later rounds, see `conversationRoundCardKey`
 * @property answer FIX_MISTAKE: the correct fragment. FILL_GAP: the missing phrase. Otherwise an example answer.
 * @property otherMistakes FIX_MISTAKE: the remaining known mistakes in [sentence], not judged on this card
 * @property check Reservation of an AI review in progress
 * @property result Final once set
 */
data class ConversationRoundStoredCard(
    val id: UUID = UUID.randomUUID(),
    val key: String,
    val type: ConversationRoundCardType,
    val sentence: String,
    val phrase: String? = null,
    val hint: String? = null,
    val answer: String,
    val otherMistakes: List<String> = emptyList(),
    val check: ConversationRoundPendingCheck? = null,
    val result: ConversationRoundCardResult? = null
)
