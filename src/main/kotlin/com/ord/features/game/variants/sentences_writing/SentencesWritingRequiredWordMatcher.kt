package com.ord.features.game.variants.sentences_writing

/**
 * Checks whether the learner's sentence includes the target vocabulary item
 * as a distinct token (or phrase), not only as a substring inside another word.
 */
object SentencesWritingRequiredWordMatcher {
    fun containsRequiredWord(answer: String, requiredWord: String): Boolean {
        val normalizedAnswer = normalizeWhitespace(answer)
        val normalizedWord = normalizeWhitespace(requiredWord)
        if (normalizedWord.isEmpty() || normalizedAnswer.isEmpty()) {
            return false
        }

        return if (normalizedWord.contains(' ')) {
            phrasePattern(normalizedWord).containsMatchIn(normalizedAnswer)
        } else {
            tokenPattern(normalizedWord).containsMatchIn(normalizedAnswer)
        }
    }

    private fun normalizeWhitespace(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun phrasePattern(phrase: String): Regex {
        val parts = phrase.split(' ').map { Regex.escape(it) }
        return Regex(parts.joinToString("[\\s-]+"), RegexOption.IGNORE_CASE)
    }

    private fun tokenPattern(token: String): Regex {
        val escaped = Regex.escape(token)
        // Allow inflected forms (e.g. infringe → infringed) while rejecting embedded substrings (pineapple ≠ apple).
        return Regex("(?<![\\p{L}\\d])$escaped[\\p{L}]*(?![\\p{L}\\d])", RegexOption.IGNORE_CASE)
    }
}