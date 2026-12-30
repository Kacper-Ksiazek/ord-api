package com.ord.features.game.variants.conversation_round.cards

import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

const val CONVERSATION_ROUND_GAP = "___"

private const val SENTENCE_ENDINGS = ".!?…"
private val WORD = Regex("""[\p{L}\p{N}]+""")
private val WHITESPACE = Regex("""\s+""")
private val DIACRITICS = Regex("""\p{M}+""")
private val MARKDOWN_EMPHASIS = Regex("""\*+|_{2,}""")

/** Shorter words are too common to recognise a phrase by, e.g. "of" or "the". */
private const val MIN_TELLING_WORD_LENGTH = 4

/**
 * In a phrase of several words only longer ones are distinctive. The function words of the taught languages are mostly
 * shorter, e.g. "what" or "been", so no list of them per language is needed.
 */
private const val MIN_DISTINCTIVE_WORD_LENGTH = 5

/** How far apart the words of a phrase may be, e.g. "look the new word up". */
private const val MAX_WORDS_BETWEEN = 3

private val NEIGHBOURING_GAPS = Regex("""$CONVERSATION_ROUND_GAP(\s+$CONVERSATION_ROUND_GAP)+""")
private val GAP_AT_THE_END = Regex("""$CONVERSATION_ROUND_GAP[^\p{L}\p{N}]*$""")

fun stripMarkdownEmphasis(text: String): String = text.replace(MARKDOWN_EMPHASIS, "")

fun collapseWhitespace(text: String): String = text.trim().replace(WHITESPACE, " ")

/** Drops what does not matter when an answer is compared: letter case, spacing, end punctuation, quote style. */
fun normalizeAnswer(text: String): String =
    collapseWhitespace(text)
        .lowercase(Locale.ROOT)
        .replace('’', '\'')
        .replace('‘', '\'')
        .trimEnd('.', '!', '?', '…', ' ')

fun sentenceRanges(text: String): List<IntRange> {
    // Whitespace is matched on its own: a pattern with the line break inside takes quadratic time on long whitespace
    val breaks = WHITESPACE.findAll(text)
        .filter { '\n' in it.value || text.getOrNull(it.range.first - 1)?.let(SENTENCE_ENDINGS::contains) == true }
        .map { it.range }
        .toList()
    val starts = listOf(0) + breaks.map { it.last + 1 }
    val ends = breaks.map { it.first } + text.length

    return starts.zip(ends) { start, end -> start until end }.filterNot { it.isEmpty() }
}

/** The sentence around [range], or several sentences when the range crosses their boundary. */
fun sentenceRangeAround(text: String, range: IntRange): IntRange {
    val touched = sentenceRanges(text).filter { it.first <= range.last && range.first <= it.last }
    return touched.first().first..touched.last().last
}

/** Occurrences of [phrase] that are not a part of a longer word. */
fun findWholePhrase(text: String, phrase: String, ignoreCase: Boolean = false): List<IntRange> {
    if (phrase.isBlank()) return emptyList()

    val before = if (phrase.first().isLetterOrDigit()) """(?<![\p{L}\p{N}])""" else ""
    val after = if (phrase.last().isLetterOrDigit()) """(?![\p{L}\p{N}])""" else ""
    val options = if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()

    return Regex(before + Regex.escape(phrase) + after, options).findAll(text).map { it.range }.toList()
}

/** True when [text] contains a distinctive word of [answer] in any form that starts the same, e.g. "neglected" for "neglect". */
fun containsAnyFormOf(text: String, answer: String): Boolean = WORD.findAll(text).any { it.value.isFormOf(answer) }

/**
 * True when the words of a [phrase] of several words follow each other in [text], also with a few words between them.
 * The first word is usually a verb that changes inside ("give", "gave", "giving"), so only its first letter has to match.
 */
fun containsLooseForm(text: String, phrase: String): Boolean {
    val phraseWords = wordsOf(phrase)
    if (phraseWords.size < 2) return false
    val textWords = wordsOf(text)

    return textWords.indices
        .filter { textWords[it].first() == phraseWords.first().first() }
        .any { start ->
            phraseWords.drop(1).fold(start as Int?) { previous, word ->
                previous?.let { (it + 1..it + 1 + MAX_WORDS_BETWEEN).firstOrNull { i -> textWords.getOrNull(i) == word } }
            } != null
        }
}

/** True when all telling words of [answer] can be read in [text], or its words follow each other there. */
fun revealsWholePhrase(text: String, answer: String): Boolean {
    if (containsLooseForm(text, answer)) return true

    val telling = wordsOf(answer).filter { it.length >= MIN_TELLING_WORD_LENGTH }
    if (telling.isEmpty()) return findWholePhrase(text, answer, ignoreCase = true).isNotEmpty()

    return telling.all { containsAnyFormOf(text, it) }
}

/**
 * Hides [answer] in a definition, so the definition can be shown as a hint: the whole phrase, and its distinctive words
 * in any form. Null when that takes more than one gap or leaves the gap at the end, because such a hint is hard to read
 * ("attractive natural views or ___"), or when the phrase can still be recognised, e.g. "giving up" for "give up".
 */
fun maskAnswer(text: String, answer: String): String? {
    val withoutPhrase = findWholePhrase(text, answer.trimEnd('.', '!', '?'), ignoreCase = true)
        .reversed()
        .fold(text) { masked, range -> masked.replaceRange(range, CONVERSATION_ROUND_GAP) }
    val masked = withoutPhrase
        .replace(WORD) { if (it.value.isFormOf(answer)) CONVERSATION_ROUND_GAP else it.value }
        .replace(NEIGHBOURING_GAPS, CONVERSATION_ROUND_GAP)

    val isReadable = masked.split(CONVERSATION_ROUND_GAP).size <= 2 && !masked.contains(GAP_AT_THE_END)

    return masked.takeIf { isReadable && !containsLooseForm(it, answer) }
}

private fun String.isFormOf(answer: String): Boolean {
    val word = comparable(this)
    return distinctiveWords(answer).any { if (it.length < 3) word == it else word.startsWith(stem(it)) }
}

/** May be empty: a phrase like "what have you been up to" is recognised only as a whole. */
private fun distinctiveWords(answer: String): List<String> {
    val words = wordsOf(answer)
    return if (words.size == 1) words else words.filter { it.length >= MIN_DISTINCTIVE_WORD_LENGTH }
}

private fun wordsOf(text: String): List<String> = WORD.findAll(comparable(text)).map { it.value }.toList()

/** A rough stem that works for every language of the app without a dictionary. */
private fun stem(word: String): String =
    word.take(maxOf(MIN_TELLING_WORD_LENGTH, (word.length * 0.6).roundToInt()))

private fun comparable(text: String): String =
    Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(DIACRITICS, "")
