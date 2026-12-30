package com.ord.features.game.variants.conversation_round.cards

import com.ord.config.GamesConfig.ConversationRound
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType

/**
 * Decides which cards a round consists of. The stored cards are picked first, then the AI gets only the mistakes and
 * sentences that do not give those cards away.
 */
class ConversationRoundPlan(
    private val material: ConversationRoundMaterial,
    private val completedCardKeys: Set<String>,
    private val missedCardKeys: Set<String>
) {
    private val candidates: List<ConversationRoundStoredCard> = createStoredCandidates()

    private val picked: List<ConversationRoundStoredCard> = candidates.fold(emptyList()) { picked, card ->
        val isTypeFull = picked.count { it.type == card.type } >= ConversationRound.MAX_STORED_CARDS_PER_TYPE
        if (isTypeFull || picked.any { it.conflictsWith(card) }) picked else picked + card
    }

    val sameRuleMistakes: List<ConversationRoundMistake> = material.mistakes
        .filter { mistake -> picked.none { it.isMadeFrom(mistake) } }
        .availableForAI { it.sameRuleKey }

    val plainSentences: List<ConversationRoundPlainSentence> = material.plainSentences
        .filter { plain -> picked.none { it.isRevealedBy(plain.sentence) } }
        .availableForAI { it.key }

    /** False when not even a perfect AI answer could make the round long enough. */
    val canReachMinimum: Boolean
        get() {
            val possibleAICards = listOf(sameRuleMistakes, plainSentences).count { it.isNotEmpty() }
            return maxOf(picked.size + possibleAICards, complete(emptyList()).size) >= ConversationRound.MIN_CARDS
        }

    /** The final cards in the order they are played: missed ones first, then as mixed as possible. */
    fun complete(aiCards: List<ConversationRoundStoredCard>): List<ConversationRoundStoredCard> {
        val safeAICards = aiCards.filter { aiCard -> picked.none { it.conflictsWith(aiCard) } }

        val cards = if (safeAICards.size < 2) fillUp(picked + safeAICards) else picked + safeAICards

        return cards
            .sortedByDescending { if (it.isMissed()) 2 else if (it in safeAICards) 1 else 0 }
            .take(ConversationRound.MAX_CARDS)
            .mixed()
    }

    private fun createStoredCandidates(): List<ConversationRoundStoredCard> {
        val fixCards = material.mistakes.sortedBy { it.indexInSentence }.map { it.toFixMistakeCard() }

        return (fixCards + material.gapCards)
            .filterNot { it.key in completedCardKeys }
            .mixed()
    }

    /** An AI card is missing: its place goes to more stored cards, over the usual limit per type. */
    private fun fillUp(cards: List<ConversationRoundStoredCard>): List<ConversationRoundStoredCard> {
        val sameRuleKeys = cards.map { it.key }.toSet()
        val usedMistakes = material.mistakes.filter { it.sameRuleKey in sameRuleKeys }

        return candidates.fold(cards) { chosen, card ->
            val isUsed = card in chosen ||
                    chosen.any { it.conflictsWith(card) } ||
                    usedMistakes.any { card.isMadeFrom(it) }
            if (isUsed || chosen.size >= ConversationRound.MAX_CARDS) chosen else chosen + card
        }
    }

    private fun List<ConversationRoundStoredCard>.mixed(): List<ConversationRoundStoredCard> =
        groupBy { it.type }.values
            .flatMap { sameType -> sameType.sortedBy { !it.isMissed() }.withIndex() }
            .sortedWith(compareBy({ !it.value.isMissed() }, { it.index }, { it.value.type }))
            .map { it.value }

    private fun <T> List<T>.availableForAI(key: (T) -> String): List<T> {
        val open = filterNot { key(it) in completedCardKeys }
        return open.filter { key(it) in missedCardKeys }.ifEmpty { open }.take(ConversationRound.MAX_AI_CANDIDATES)
    }

    private fun ConversationRoundStoredCard.isMissed() = key in missedCardKeys
}

private fun ConversationRoundStoredCard.isMadeFrom(mistake: ConversationRoundMistake) =
    key == mistake.toFixMistakeCard().key

private fun ConversationRoundStoredCard.conflictsWith(other: ConversationRoundStoredCard): Boolean {
    val isSameTask = type == other.type &&
            normalizeAnswer(answer) == normalizeAnswer(other.answer) &&
            phrase?.let(::normalizeAnswer) == other.phrase?.let(::normalizeAnswer)

    return isSameTask || isRevealedBy(other.visibleText()) || other.isRevealedBy(visibleText())
}

private fun ConversationRoundStoredCard.visibleText() = "$sentence\n${hint.orEmpty()}"

/** A corrected fragment is often a common word such as "have", so only longer ones count as given away. */
private fun ConversationRoundStoredCard.isRevealedBy(text: String): Boolean = when (type) {
    ConversationRoundCardType.FILL_GAP -> revealsWholePhrase(text, answer)
    ConversationRoundCardType.FIX_MISTAKE -> answer.length >= MIN_TELLING_FIX_LENGTH &&
            findWholePhrase(text, answer, ignoreCase = true).isNotEmpty()

    else -> normalizeAnswer(text).contains(normalizeAnswer(answer))
}

private const val MIN_TELLING_FIX_LENGTH = 8
