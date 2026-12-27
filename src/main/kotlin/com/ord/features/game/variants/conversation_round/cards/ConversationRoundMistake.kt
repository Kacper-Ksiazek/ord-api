package com.ord.features.game.variants.conversation_round.cards

import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import java.util.UUID

/**
 * One mistake of the learner. It can become a FIX_MISTAKE card or the base of a SAME_RULE card, never both in one round.
 *
 * @property indexInSentence 0 for the first mistake of a sentence, so that rounds prefer different sentences
 */
data class ConversationRoundMistake(
    val messageId: UUID,
    val sentence: String,
    val phrase: String,
    val correctForm: String,
    val explanation: String,
    val indexInSentence: Int,
    val otherMistakes: List<String>
) {
    val sameRuleKey: String
        get() = conversationRoundCardKey(ConversationRoundCardType.SAME_RULE, messageId, phrase)

    fun toFixMistakeCard() = ConversationRoundStoredCard(
        key = conversationRoundCardKey(ConversationRoundCardType.FIX_MISTAKE, messageId, phrase),
        type = ConversationRoundCardType.FIX_MISTAKE,
        sentence = sentence,
        phrase = phrase,
        answer = correctForm,
        otherMistakes = otherMistakes
    )
}
