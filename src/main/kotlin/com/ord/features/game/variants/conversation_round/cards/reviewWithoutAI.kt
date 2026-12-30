package com.ord.features.game.variants.conversation_round.cards

import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.json.ConversationRoundCardResult
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import com.ord.features.game.variants.shared.enums.WordAnswerScore

/** Null when only the AI can judge the answer. */
fun ConversationRoundStoredCard.reviewWithoutAI(userAnswer: String): ConversationRoundCardResult? = when {
    userAnswer.isBlank() -> ConversationRoundCardResult(WordAnswerScore.INCORRECT)
    type == ConversationRoundCardType.FILL_GAP -> ConversationRoundCardResult(
        WordAnswerScore.reviewUserAnswer(
            userAnswer = normalizeAnswer(userAnswer),
            expectedAnswer = normalizeAnswer(answer),
            difficulty = GameDifficulty.MEDIUM
        )
    )
    type == ConversationRoundCardType.FIX_MISTAKE && isExactFix(userAnswer) ->
        ConversationRoundCardResult(WordAnswerScore.CORRECT)

    else -> null
}

/** The learner may write only the fragment or the whole sentence. */
private fun ConversationRoundStoredCard.isExactFix(userAnswer: String): Boolean {
    val wrongPhrase = phrase.orEmpty()
    // When the mistake is the letter case or punctuation itself, they decide and cannot be ignored
    val isOnlyFormatting = normalizeAnswer(wrongPhrase) == normalizeAnswer(answer)
    val comparable: (String) -> String = if (isOnlyFormatting) ::collapseWhitespace else ::normalizeAnswer

    // An unchanged sentence is still the wrong one
    val correctedSentence = sentence.replaceFirst(wrongPhrase, answer).takeIf { it != sentence }

    return listOfNotNull(answer, correctedSentence)
        .any { comparable(it) == comparable(userAnswer) }
}
