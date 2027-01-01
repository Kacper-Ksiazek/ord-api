package com.ord.features.conversation.models.conversation_user_message_analysis

import com.ord.features.conversation.api.facades.helpers.ai_responses.ConversationUserMessageAnalysisPayload
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageErrorType
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageMistakeSeverity
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageStrengthType
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageMistake
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageStrength
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("ConversationUserMessageAnalysisSanitizer")
class ConversationUserMessageAnalysisSanitizerTest {
    private val sanitizer = ConversationUserMessageAnalysisSanitizer

    @Test
    fun `drops strength that is a prefix of a mistake phrase`() {
        val mistake = mistake("What do you usually doing", "What do you usually do")
        val strength = strength("What do you usually")

        sanitizer.overlapsAnyMistake(strength, setOf(mistake)) shouldBe true
    }

    @Test
    fun `drops single-word strengths as trivial`() {
        sanitizer.isTrivialStrength(strength("Yesterday")) shouldBe true
        sanitizer.isTrivialStrength(strength("to the mountains")) shouldBe false
    }

    @Test
    fun `sanitize removes overlapping and trivial strengths from payload`() {
        val payload = ConversationUserMessageAnalysisPayload(
            isSabotage = false,
            correctedMessage = "Yesterday I went to the mountains. What do you usually do in winter?",
            tutorComment = "Good effort.",
            grammar = 7,
            vocabulary = 5,
            naturalness = 5,
            coherenceWithContext = 8,
            mistakes = setOf(
                mistake("What do you usually doing", "What do you usually do"),
                mistake("I go", "I went"),
            ),
            strengths = setOf(
                strength("Yesterday"),
                strength("What do you usually"),
                strength("to the mountains"),
            ),
            suggestions = emptySet(),
        )

        val result = sanitizer.sanitize(payload)

        result.strengths.map { it.phrase }.toSet() shouldBe setOf("to the mountains")
    }

    @Test
    fun `phrasesOverlap treats identical phrases as overlapping`() {
        sanitizer.phrasesOverlap("have very fun", "have very fun") shouldBe true
    }

    private fun mistake(phrase: String, correctForm: String) = ConversationMessageMistake(
        phrase = phrase,
        severity = ConversationMessageMistakeSeverity.MODERATE,
        errorType = ConversationMessageErrorType.GRAMMAR,
        explanation = "Stub",
        correctForm = correctForm,
    )

    private fun strength(phrase: String) = ConversationMessageStrength(
        phrase = phrase,
        strengthType = ConversationMessageStrengthType.GRAMMAR,
        explanation = "Stub",
    )
}