package com.ord.features.game.variants.conversation_round.cards

import com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedPhraseTip
import com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedVocabularyTip
import com.ord.features.conversation.models.conversation.ConversationDTO
import com.ord.features.conversation.models.conversation_message.ConversationAIMessageDTO
import com.ord.features.conversation.models.conversation_message.ConversationUserMessageDTO
import com.ord.features.conversation.models.conversation_user_message_analysis.ConversationUserMessageAnalysisDTO
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageMistake
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType

private const val MAX_SENTENCE_LENGTH = 300
private const val MIN_PLAIN_SENTENCE_WORDS = 4

/**
 * Everything the cards of one conversation can be made of, always in the same order. The stored mistakes and tips are
 * Sets whose order changes between restarts, so each of them is sorted explicitly.
 */
data class ConversationRoundMaterial(
    val mistakes: List<ConversationRoundMistake>,
    val gapCards: List<ConversationRoundStoredCard>,
    val plainSentences: List<ConversationRoundPlainSentence>
)

fun ConversationRoundMaterial(conversation: ConversationDTO): ConversationRoundMaterial {
    val reviewedMessages = conversation.messages
        .filterIsInstance<ConversationUserMessageDTO>()
        .mapNotNull { message -> message.analysis?.takeIf { !it.isSabotage }?.let { message to it } }

    return ConversationRoundMaterial(
        mistakes = reviewedMessages.flatMap { (message, analysis) -> findMistakes(message, analysis) },
        gapCards = conversation.messages.filterIsInstance<ConversationAIMessageDTO>().flatMap(::createGapCards),
        plainSentences = reviewedMessages.flatMap { (message, analysis) -> findPlainSentences(message, analysis) }
    )
}

private data class LocatedMistake(val range: IntRange, val mistake: ConversationMessageMistake)

private fun findMistakes(
    message: ConversationUserMessageDTO,
    analysis: ConversationUserMessageAnalysisDTO
): List<ConversationRoundMistake> {
    val located = analysis.mistakes
        .filter { it.correctForm.isNotBlank() && it.correctForm.trim() != it.phrase.trim() }
        .mapNotNull { mistake ->
            // A phrase that occurs twice is skipped: nobody can tell which one is wrong
            findWholePhrase(message.content, mistake.phrase).singleOrNull()?.let { LocatedMistake(it, mistake) }
        }
        .sortedWith(
            compareBy<LocatedMistake> { it.range.first }
                .thenByDescending { it.range.last }
                .thenBy { it.mistake.correctForm }
                .thenBy { it.mistake.explanation }
        )
        // Two corrections of the same words would contradict each other
        .fold(emptyList<LocatedMistake>()) { kept, next ->
            if (kept.isNotEmpty() && next.range.first <= kept.last().range.last) kept else kept + next
        }

    return located
        .groupBy { sentenceRangeAround(message.content, it.range) }
        .flatMap { (sentenceRange, mistakes) ->
            val sentence = message.content.substring(sentenceRange)

            mistakes.mapIndexedNotNull { index, (range, mistake) ->
                // The client highlights the first match, which may be inside another word, e.g. "a" in "was"
                if (sentence.indexOf(mistake.phrase) != range.first - sentenceRange.first) return@mapIndexedNotNull null

                ConversationRoundMistake(
                    messageId = message.id,
                    sentence = sentence,
                    phrase = mistake.phrase,
                    correctForm = mistake.correctForm.trim(),
                    explanation = mistake.explanation,
                    indexInSentence = index,
                    otherMistakes = mistakes
                        .filter { it.mistake != mistake }
                        .map { "${it.mistake.phrase} -> ${it.mistake.correctForm}" }
                )
            }
        }
}

private fun findPlainSentences(
    message: ConversationUserMessageDTO,
    analysis: ConversationUserMessageAnalysisDTO
): List<ConversationRoundPlainSentence> {
    // A mistake that cannot be located could be in any sentence
    if (analysis.mistakes.any { !message.content.contains(it.phrase, ignoreCase = true) }) return emptyList()

    return sentenceRanges(message.content)
        .map { message.content.substring(it).trim() }
        .filter { sentence ->
            sentence.length <= MAX_SENTENCE_LENGTH &&
                    sentence.split(' ').size >= MIN_PLAIN_SENTENCE_WORDS &&
                    analysis.mistakes.none { sentence.contains(it.phrase, ignoreCase = true) }
        }
        .distinct()
        .map { ConversationRoundPlainSentence(messageId = message.id, sentence = it) }
}

private data class Tip(val phrase: String, val meaning: String, val exampleSentences: List<String>)

private fun AnnotatedPhraseTip.toTip() = Tip(phrase.toGapAnswer(), meaning, exampleSentences)

private fun AnnotatedVocabularyTip.toTip() = Tip(word.toGapAnswer(), definition, exampleSentences)

/** Some phrase tips end with an open ellipsis, e.g. "I actually...". */
private fun String.toGapAnswer() = collapseWhitespace(stripMarkdownEmphasis(this)).trimEnd('.', '…', ',', ' ')

private fun createGapCards(message: ConversationAIMessageDTO): List<ConversationRoundStoredCard> {
    val learningTips = message.learningTips ?: return emptyList()
    val tips = learningTips.phraseTips.map { it.toTip() } + learningTips.vocabularyTips.map { it.toTip() }

    return tips
        .sortedWith(compareBy({ it.phrase }, { it.meaning }, { it.exampleSentences.joinToString() }))
        .distinctBy { it.phrase.lowercase() }
        .mapNotNull { tip -> createGapCard(message, tip) }
}

private fun createGapCard(message: ConversationAIMessageDTO, tip: Tip): ConversationRoundStoredCard? {
    val hint = maskAnswer(stripMarkdownEmphasis(tip.meaning).trim(), tip.phrase) ?: return null
    if (tip.phrase.none { it.isLetter() } || hint.none { it.isLetter() }) return null

    val aiMessage = stripMarkdownEmphasis(message.content)
    val sentences = tip.exampleSentences.map { stripMarkdownEmphasis(it).trim() } +
            sentenceRanges(aiMessage).map { aiMessage.substring(it).trim() }

    val (sentence, answer) = sentences
        .filter { it.length <= MAX_SENTENCE_LENGTH }
        .firstNotNullOfOrNull { sentence -> cutOut(sentence, tip.phrase) }
        ?: return null

    return ConversationRoundStoredCard(
        key = conversationRoundCardKey(ConversationRoundCardType.FILL_GAP, message.id, tip.phrase.lowercase()),
        type = ConversationRoundCardType.FILL_GAP,
        sentence = sentence,
        hint = hint,
        answer = answer
    )
}

/**
 * Null when the phrase is missing, when it is a complete sentence with nothing around it to guess it from, or when the
 * rest would give it away.
 */
private fun cutOut(sentence: String, phrase: String): Pair<String, String>? {
    val range = findWholePhrase(sentence, phrase, ignoreCase = true).singleOrNull() ?: return null
    val ownSentence = sentenceRangeAround(sentence, range)
    val context = sentence.substring(ownSentence.first, range.first) +
            sentence.substring(range.last + 1, ownSentence.last + 1)

    if (context.none { it.isLetter() } || containsAnyFormOf(sentence.removeRange(range), phrase)) return null

    return sentence.replaceRange(range, CONVERSATION_ROUND_GAP) to phrase
}
