package com.ord.features.game.variants.conversation_round.cards

import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.extensions.getNumberOfAllowedMistakes
import com.ord.features.game.model.ongoing_game.json.ConversationRoundCardResult
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import com.ord.features.game.variants.shared.enums.WordAnswerScore

/** Null when only the AI can judge the answer. */
fun ConversationRoundStoredCard.reviewWithoutAI(userAnswer: String): ConversationRoundCardResult? = when {
    userAnswer.isBlank() -> ConversationRoundCardResult(WordAnswerScore.INCORRECT)
    type == ConversationRoundCardType.FILL_GAP -> ConversationRoundCardResult(scoreTypedPhrase(userAnswer, answer))
    type == ConversationRoundCardType.FIX_MISTAKE && isExactFix(userAnswer) ->
        ConversationRoundCardResult(WordAnswerScore.CORRECT)

    else -> null
}

/**
 * Allows as many typos as the other typing games. Those compare letters by position, which accepts "break" for
 * "break the ice" and rejects one skipped letter, so whole phrases are compared by edit distance.
 */
private fun scoreTypedPhrase(userAnswer: String, expectedAnswer: String): WordAnswerScore {
    val typos = editDistance(normalizeAnswer(userAnswer), normalizeAnswer(expectedAnswer))

    return when {
        typos == 0 -> WordAnswerScore.CORRECT
        typos <= GameDifficulty.MEDIUM.getNumberOfAllowedMistakes() -> WordAnswerScore.HALF_CORRECT
        else -> WordAnswerScore.INCORRECT
    }
}

/** The learner may write only the fragment or the whole sentence. */
private fun ConversationRoundStoredCard.isExactFix(userAnswer: String): Boolean {
    val wrongPhrase = phrase.orEmpty()
    // When the mistake is the letter case or punctuation itself, they decide and cannot be ignored
    val isOnlyFormatting = normalizeAnswer(wrongPhrase) == normalizeAnswer(answer)
    val comparable: (String) -> String = if (isOnlyFormatting) ::collapseWhitespace else ::normalizeAnswer

    return listOf(answer, sentence.replaceFirst(wrongPhrase, answer))
        .any { comparable(it) == comparable(userAnswer) }
}

private fun editDistance(first: String, second: String): Int {
    var previous = IntArray(second.length + 1) { it }

    first.forEachIndexed { i, firstChar ->
        val current = IntArray(second.length + 1)
        current[0] = i + 1
        second.forEachIndexed { j, secondChar ->
            val substitution = previous[j] + if (firstChar == secondChar) 0 else 1
            current[j + 1] = minOf(substitution, previous[j + 1] + 1, current[j] + 1)
        }
        previous = current
    }

    return previous.last()
}
