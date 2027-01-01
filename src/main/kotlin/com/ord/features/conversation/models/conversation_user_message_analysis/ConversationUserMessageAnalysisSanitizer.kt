package com.ord.features.conversation.models.conversation_user_message_analysis

import com.ord.features.conversation.api.facades.helpers.ai_responses.ConversationUserMessageAnalysisPayload
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageMistake
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageStrength

/**
 * Deterministic cleanup of AI message analysis so strengths never contradict mistakes
 * and trivial one-word highlights are dropped.
 */
object ConversationUserMessageAnalysisSanitizer {
    private val whitespace = Regex("""\s+""")

    /** Minimum word count for a strength phrase (after normalization). */
    const val MIN_STRENGTH_WORDS: Int = 2

    fun sanitize(payload: ConversationUserMessageAnalysisPayload): ConversationUserMessageAnalysisPayload {
        if (payload.isSabotage) {
            return payload
        }

        val filteredStrengths = payload.strengths
            .filter { strength -> !isTrivialStrength(strength) }
            .filter { strength -> !overlapsAnyMistake(strength, payload.mistakes) }
            .toSet()

        return payload.copy(strengths = filteredStrengths)
    }

    fun isTrivialStrength(strength: ConversationMessageStrength): Boolean =
        countWords(strength.phrase) < MIN_STRENGTH_WORDS

    fun overlapsAnyMistake(
        strength: ConversationMessageStrength,
        mistakes: Set<ConversationMessageMistake>,
    ): Boolean = mistakes.any { mistake -> phrasesOverlap(strength.phrase, mistake.phrase) }

    /**
     * Two phrases overlap if either normalized string contains the other,
     * or they share a significant contiguous substring (covers mistake ⊃ strength prefixes).
     */
    fun phrasesOverlap(a: String, b: String): Boolean {
        val left = normalize(a)
        val right = normalize(b)
        if (left.isEmpty() || right.isEmpty()) {
            return false
        }
        if (left == right) {
            return true
        }
        if (left.length >= right.length) {
            if (left.contains(right)) return true
        } else {
            if (right.contains(left)) return true
        }

        val minLen = minOf(left.length, right.length)
        if (minLen < 4) {
            return false
        }

        val overlapThreshold = maxOf(4, minLen / 2)
        return longestCommonSubstringLength(left, right) >= overlapThreshold
    }

    private fun normalize(text: String): String =
        text.trim().lowercase().replace(whitespace, " ")

    private fun countWords(text: String): Int =
        normalize(text).split(" ").count { it.isNotEmpty() }

    private fun longestCommonSubstringLength(a: String, b: String): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        var best = 0
        val dp = IntArray(b.length + 1)
        for (i in a.indices) {
            var prev = 0
            for (j in b.indices) {
                val temp = dp[j + 1]
                dp[j + 1] = if (a[i] == b[j]) {
                    val len = prev + 1
                    if (len > best) best = len
                    len
                } else {
                    0
                }
                prev = temp
            }
        }
        return best
    }
}