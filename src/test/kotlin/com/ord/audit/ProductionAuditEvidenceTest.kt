package com.ord.audit

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.api.facades.helpers.ai_responses.ConversationUserMessageAnalysisPayload
import com.ord.features.conversation.api.facades.helpers.ai_responses.OpenAIReviewedMessage
import com.ord.features.conversation.api.facades.helpers.ai_responses.OpenAISuggestion
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.api.requests.dto.RecentInterlocutorInfo
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.models.conversation.enums.ConversationType
import com.ord.features.conversation.models.conversation_user_message_analysis.ConversationUserMessageAnalysisSanitizer
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageErrorType
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageMistakeSeverity
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageStrengthType
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageMistake
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageStrength
import com.ord.features.conversation.services.AIInterlocutorAvatarSelector
import com.ord.features.conversation.services.AIInterlocutorGenerationSessionStore
import com.ord.features.conversation.services.InterlocutorAvatarSelectionInput
import java.util.UUID
import kotlin.random.Random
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
    fun regenerateAvatarEvidence() {
        println("--- REGENERATE EVIDENCE (stubbed LLM — no live OpenAI) ---")
        println("Scenario: user has ten recentInterlocutors covering all eight avatars (ord-frontend PR #143).")
        println("POST: recentInterlocutors + excludeAvatarIds (create-flow picks) + server session.")
        println()

        data class Pick(val step: Int, val avatarId: String, val gender: String)

        fun genderFor(avatarId: String): String =
            ConversationAIBotAvatar.getSelectableAvatars()
                .first { it.id == avatarId }
                .gender
                .toString()

        val allIds = ConversationAIBotAvatar.getSelectableAvatars().map { it.id }
        val fullRecents = allIds.mapIndexed { index, id ->
            RecentInterlocutorInfo(avatarId = id, name = "Stored-$index")
        }
        val baseRequest = GenerateAIInterlocutorDataRequest(
            topic = "If you could travel anywhere, where would you go?",
            conversationType = ConversationType.SMALL_TALK,
            language = LanguageName.ENGLISH,
            recentInterlocutors = fullRecents,
        )

        fun selectMergedLegacyAllBlocked(random: Random): ConversationAIBotAvatar {
            val merged = (allIds + fullRecents.map { it.avatarId }).toSet()
            var candidates = ConversationAIBotAvatar.getSelectableAvatars()
                .filter { it.id !in merged }
            if (candidates.isEmpty()) {
                candidates = ConversationAIBotAvatar.getSelectableAvatars()
            }
            return candidates.random(random)
        }

        val beforePicks = (0 until 8).map { step ->
            val avatar = selectMergedLegacyAllBlocked(Random(4_001 + step))
            Pick(step + 1, avatar.id, genderFor(avatar.id))
        }

        val store = AIInterlocutorGenerationSessionStore()
        val userId = UUID.fromString("00000000-0000-0000-0000-000000000099")
        val sessionKey = store.generationSessionKey(userId, baseRequest)
        val excludeIds = linkedSetOf<String>()
        val afterPicks = mutableListOf<Pick>()
        repeat(8) { step ->
            val body = baseRequest.copy(excludeAvatarIds = excludeIds.toList())
            val strict = InterlocutorAvatarSelectionInput.strictBlockedAvatarIds(
                sessionAvatars = store.avatarsShownInSession(sessionKey),
                excludeAvatarIds = body.excludeAvatarIds,
            )
            val order = InterlocutorAvatarSelectionInput.recentAvatarOrderMostRecentFirst(
                body = body,
                persistedConversationAvatarIds = emptyList(),
            )
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(strict, order, Random(5_000 + step))
            store.rememberAvatar(sessionKey, avatar.id)
            excludeIds.add(avatar.id)
            afterPicks.add(Pick(step + 1, avatar.id, genderFor(avatar.id)))
        }

        println("BEFORE (#202 merged block + AIInterlocutorAvatarSelector.kt:28-30 full-pool fallback):")
        beforePicks.forEach { p ->
            println("  ${p.step}. ${p.avatarId} | ${p.gender}")
        }
        println("  avatarIds: ${beforePicks.map { it.avatarId }}")
        println("  back-to-back repeats: ${beforePicks.zipWithNext().count { it.first.avatarId == it.second.avatarId }}")
        println()
        println("AFTER (strict=session+exclude; recents=ordering — AIInterlocutorAvatarSelector.kt + ConversationAuxiliaryFacadeImpl.kt):")
        afterPicks.forEach { p ->
            println("  ${p.step}. ${p.avatarId} | ${p.gender}")
        }
        println("  avatarIds: ${afterPicks.map { it.avatarId }}")
        println("  distinct: ${afterPicks.map { it.avatarId }.toSet().size}")
        println("  back-to-back repeats: ${afterPicks.zipWithNext().count { it.first.avatarId == it.second.avatarId }}")
        println("--- END REGENERATE ---")
    }
}