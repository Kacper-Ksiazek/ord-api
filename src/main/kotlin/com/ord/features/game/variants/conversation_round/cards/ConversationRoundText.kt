package com.ord.features.game.variants.conversation_round.cards

import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

const val CONVERSATION_ROUND_GAP = "___"

private val SENTENCE_BREAK = Regex("""(?<=[.!?…])\s+|\s*\n\s*""")
private val WORD = Regex("""[\p{L}\p{N}]+""")
private val WHITESPACE = Regex("""\s+""")
private val DIACRITICS = Regex("""\p{M}+""")
private val MARKDOWN_EMPHASIS = Regex("""\*+|_{2,}""")

/** Words shorter than this are too common to give an answer away, e.g. "of" or "the". */
private const val MIN_TELLING_WORD_LENGTH = 4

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
    val breaks = SENTENCE_BREAK.findAll(text).map { it.range }.toList()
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

/** True when [text] contains a word of [answer] in any form that starts the same, e.g. "neglected" for "neglect". */
fun containsAnyFormOf(text: String, answer: String): Boolean = WORD.findAll(text).any { it.value.isFormOf(answer) }

/** True when all telling words of [answer] can be read in [text]. */
fun revealsWholePhrase(text: String, answer: String): Boolean {
    val telling = tellingWords(answer)
    if (telling.none { it.length >= MIN_TELLING_WORD_LENGTH }) {
        return findWholePhrase(text, answer, ignoreCase = true).isNotEmpty()
    }

    return telling.all { containsAnyFormOf(text, it) }
}

/** Replaces every word of [answer], in any form, so a definition can be shown as a hint. */
fun maskAnswer(text: String, answer: String): String =
    text.replace(WORD) { if (it.value.isFormOf(answer)) CONVERSATION_ROUND_GAP else it.value }

private fun String.isFormOf(answer: String): Boolean {
    val word = comparable(this)
    return tellingWords(answer).any { if (it.length < 3) word == it else word.startsWith(stem(it)) }
}

private fun tellingWords(answer: String): List<String> {
    val words = WORD.findAll(comparable(answer)).map { it.value }.toList()
    return words.filter { it.length >= MIN_TELLING_WORD_LENGTH }.ifEmpty { words }
}

/** A rough stem that works for every language of the app without a dictionary. */
private fun stem(word: String): String =
    word.take(maxOf(MIN_TELLING_WORD_LENGTH, (word.length * 0.6).roundToInt()))

private fun comparable(text: String): String =
    Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(DIACRITICS, "")
