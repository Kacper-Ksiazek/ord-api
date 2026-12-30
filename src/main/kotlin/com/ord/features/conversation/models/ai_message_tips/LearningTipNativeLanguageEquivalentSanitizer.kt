package com.ord.features.conversation.models.ai_message_tips

import com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedGrammarTip
import com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedPhraseTip

/**
 * Normalizes AI-produced `nativeLanguageEquivalent` values so they match what the client displays:
 * a translation of the tip's quoted [AnnotatedGrammarTip.phrase] / [AnnotatedPhraseTip.phrase],
 * not translations of [com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedGrammarTip.exampleSentences]
 * or a fragment gloss of a long sentence.
 */
object LearningTipNativeLanguageEquivalentSanitizer {
    private val slashSplit = Regex("""\s*/\s*""")
    private val whitespace = Regex("""\s+""")

    fun sanitizeGrammarTip(tip: AnnotatedGrammarTip): AnnotatedGrammarTip =
        tip.copy(nativeLanguageEquivalent = sanitize(tip.phrase, tip.exampleSentences, tip.nativeLanguageEquivalent))

    fun sanitizePhraseTip(tip: AnnotatedPhraseTip): AnnotatedPhraseTip =
        tip.copy(nativeLanguageEquivalent = sanitize(tip.phrase, tip.exampleSentences, tip.nativeLanguageEquivalent))

    internal fun sanitize(phrase: String, exampleSentences: List<String>, nativeLanguageEquivalent: String): String {
        val native = nativeLanguageEquivalent.trim()
        if (native.isEmpty()) return native

        val parts = native.split(slashSplit).map { it.trim() }.filter { it.isNotEmpty() }
        val examples = exampleSentences.map { stripBoldMarkup(it).trim() }.filter { it.isNotEmpty() }

        if (parts.size >= 2 && examples.isNotEmpty() && parts.size == examples.size) {
            return ""
        }

        val phraseSentenceCount = countSentences(phrase)
        val translatedSentenceLikeParts = parts.count { endsLikeSentence(it) }
        if (parts.size >= 2 && phraseSentenceCount <= 1 && translatedSentenceLikeParts >= 2) {
            return ""
        }

        val phraseWords = countWords(phrase)
        if (phraseWords >= 8) {
            val maxPartWords = parts.maxOfOrNull { countWords(it) } ?: 0
            if (maxPartWords < phraseWords / 2) {
                return ""
            }
        }

        return native
    }

    private fun stripBoldMarkup(text: String): String = text.replace("**", "")

    private fun countWords(text: String): Int =
        text.split(whitespace).count { it.isNotBlank() }

    private fun countSentences(text: String): Int {
        val terminators = text.count { it == '.' || it == '?' || it == '!' }
        return maxOf(1, terminators)
    }

    private fun endsLikeSentence(text: String): Boolean {
        val last = text.lastOrNull() ?: return false
        return last == '.' || last == '?' || last == '!'
    }
}