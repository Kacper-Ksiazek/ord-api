package com.ord.features.game.model.ongoing_game.json

import java.util.UUID

/** The whole round: unlike in the other games, results are added here card by card before the game is finished. */
data class ConversationRoundProperAnswers(
    val cards: List<ConversationRoundStoredCard>
) {
    fun card(cardId: UUID): ConversationRoundStoredCard? = cards.find { it.id == cardId }

    fun withCard(card: ConversationRoundStoredCard) = copy(cards = cards.map { if (it.id == card.id) card else it })
}
