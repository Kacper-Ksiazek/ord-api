package com.ord.audit

import com.ord.features.conversation.api.facades.helpers.ai_responses.ConversationUserMessageAnalysisPayload
import com.ord.features.conversation.api.facades.helpers.ai_responses.OpenAIReviewedMessage
import com.ord.features.conversation.api.facades.helpers.ai_responses.OpenAISuggestion
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.models.conversation_user_message_analysis.ConversationUserMessageAnalysisSanitizer
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageErrorType
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageMistakeSeverity
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageStrengthType
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageMistake
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageStrength
import com.ord.features.conversation.services.AIInterlocutorAvatarSelector
import org.junit.jupiter.api.Test

/**
 * Manual evidence for the production audit PR — run with:
 * `./mvnw -Dtest=ProductionAuditEvidenceTest test`
 */
class ProductionAuditEvidenceTest {
    @Test
    fun printAnalysisBeforeAndAfter() {
        val rawLlm = OpenAIReviewedMessage(
            sabotage = "",
            correctedMessage = "Yesterday I went to the mountains and I had a lot of fun with my friend. What do you usually do in winter?",
            tutorComment = "Stub tutor comment.",
            grammar = 7,
            vocabulary = 5,
            naturalness = 5,
            coherenceWithContext = 8,
            mistakes = listOf(
                ConversationMessageMistake(
                    phrase = "I go",
                    severity = ConversationMessageMistakeSeverity.MODERATE,
                    errorType = ConversationMessageErrorType.GRAMMAR,
                    explanation = "Past tense needed.",
                    correctForm = "I went",
                ),
                ConversationMessageMistake(
                    phrase = "I have very fun time",
                    severity = ConversationMessageMistakeSeverity.MODERATE,
                    errorType = ConversationMessageErrorType.GRAMMAR,
                    explanation = "Use 'had a lot of fun'.",
                    correctForm = "I had a lot of fun",
                ),
                ConversationMessageMistake(
                    phrase = "What do you usually doing",
                    severity = ConversationMessageMistakeSeverity.MODERATE,
                    errorType = ConversationMessageErrorType.GRAMMAR,
                    explanation = "Use base verb after 'do'.",
                    correctForm = "What do you usually do",
                ),
            ),
            strengths = listOf(
                ConversationMessageStrength("Yesterday", ConversationMessageStrengthType.GRAMMAR, "Time marker."),
                ConversationMessageStrength(
                    "to the mountains",
                    ConversationMessageStrengthType.VOCABULARY,
                    "Good collocation.",
                ),
                ConversationMessageStrength(
                    "What do you usually",
                    ConversationMessageStrengthType.COMMUNICATION,
                    "Asking a follow-up question.",
                ),
            ),
            suggestions = listOf(
                OpenAISuggestion(
                    original = "to the mountains",
                    suggestionType = com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageSuggestionType.VOCABULARY,
                    alternatives = listOf("up in the mountains"),
                    explanation = "Stub.",
                ),
            ),
        )

        val before = ConversationUserMessageAnalysisPayload(
            isSabotage = false,
            correctedMessage = rawLlm.correctedMessage,
            tutorComment = rawLlm.tutorComment,
            grammar = rawLlm.grammar,
            vocabulary = rawLlm.vocabulary,
            naturalness = rawLlm.naturalness,
            coherenceWithContext = rawLlm.coherenceWithContext,
            mistakes = rawLlm.mistakes.toSet(),
            strengths = rawLlm.strengths.toSet(),
            suggestions = emptySet(),
        )
        val after = ConversationUserMessageAnalysisSanitizer.sanitize(before)

        println("--- ANALYSIS EVIDENCE (stubbed LLM — not live OpenAI) ---")
        println("User sentence: Yesterday I go to the mountains and I have very fun time with my friend. What do you usually doing in winter?")
        println()
        println("BEFORE (main — raw LLM mapped to domain, no post-filter):")
        println("  mistakes: ${before.mistakes.map { it.phrase }}")
        println("  strengths: ${before.strengths.map { it.phrase }}")
        println()
        println("AFTER (branch — ConversationUserMessageAnalysisSanitizer):")
        println("  mistakes: ${after.mistakes.map { it.phrase }}")
        println("  strengths: ${after.strengths.map { it.phrase }}")
        println("--- END ANALYSIS ---")
    }

    @Test
    fun eightSequentialInterlocutors() {
        val recent = mutableSetOf<String>()
        val lines = mutableListOf<String>()

        repeat(8) { index ->
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(recent)
            lines += "${index + 1}. ${avatar.id} (${avatar.name})"
            recent.add(avatar.id)
        }

        val uniqueIds = lines.map { it.substringAfter(". ").substringBefore(" ") }.toSet()

        println("--- INTERLOCUTORS EVIDENCE (deterministic server avatar selection, no LLM) ---")
        println("Selectable pool size: ${ConversationAIBotAvatar.getSelectableAvatars().size}")
        lines.forEach { println(it) }
        println("Unique avatar ids in 8 picks: ${uniqueIds.size} (expected 8 until pool exhausted)")
        println("--- END INTERLOCUTORS ---")
    }
}