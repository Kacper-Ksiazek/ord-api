package com.ord.features.game.variants.conversation_round.cards

import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import java.util.UUID

/** Depends only on stored data, so the same card has the same key in every round and after a restart. */
fun conversationRoundCardKey(type: ConversationRoundCardType, messageId: UUID, content: String): String =
    UUID.nameUUIDFromBytes("$type|$messageId|$content".toByteArray()).toString()
