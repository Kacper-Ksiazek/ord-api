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
import com.ord.features.conversation.services.InterlocutorAvatarBlockedIds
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
        println("--- REGENERATE EVIDENCE (stubbed — mirrors frontend request shape, no live OpenAI) ---")
        println("POST body: topic, conversationType, language, recentInterlocutors from localStorage (unshift after each success).")
        println("excludeAvatarIds: not sent by ord-frontend today.")
        println("Heroku web dyno count: unknown (not in ord-api repo).")
        println()

        data class Pick(val name: String, val avatarId: String, val gender: String)

        fun genderFor(avatarId: String): String =
            ConversationAIBotAvatar.getSelectableAvatars()
                .first { it.id == avatarId }
                .gender
                .toString()

        val userId = UUID.fromString("00000000-0000-0000-0000-000000000099")
        val baseRequest = GenerateAIInterlocutorDataRequest(
            topic = "If you could travel anywhere, where would you go?",
            conversationType = ConversationType.SMALL_TALK,
            language = LanguageName.ENGLISH,
        )

        // BEFORE: production pattern needs blocked = only the previous avatar on each call
        // (ConversationAuxiliaryFacadeImpl.kt ~137-145 merge + empty session + empty localStorage).
        fun findProductionFailureSeed(): Int =
            (0 until 200_000).first { baseSeed ->
                var previous: ConversationAIBotAvatar? = null
                val picks = mutableListOf<ConversationAIBotAvatar>()
                repeat(3) { callIndex ->
                    val blocked = if (previous != null) setOf(previous!!.id) else emptySet()
                    val avatar = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(baseSeed + callIndex))
                    picks.add(avatar)
                    previous = avatar
                }
                picks[0] == ConversationAIBotAvatar.AVATAR_ALPHA &&
                    picks[1] == ConversationAIBotAvatar.AVATAR_BETA &&
                    picks[2] == ConversationAIBotAvatar.AVATAR_ALPHA
            }

        val failureSeed = findProductionFailureSeed()
        val beforeCalls = mutableListOf<Pick>()
        var previousAvatarId: String? = null
        repeat(7) { i ->
            val blocked = previousAvatarId?.let { setOf(it) } ?: emptySet()
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(failureSeed + i))
            previousAvatarId = avatar.id
            beforeCalls.add(Pick("Stub-$i", avatar.id, genderFor(avatar.id)))
        }

        // AFTER: localStorage accumulation + session remember immediately after select (same seeds for avatar picks).
        val store = AIInterlocutorGenerationSessionStore()
        val sessionKey = store.generationSessionKey(userId, baseRequest)
        val localStorage = mutableListOf<RecentInterlocutorInfo>()
        val afterCalls = mutableListOf<Pick>()
        repeat(7) { i ->
            val body = baseRequest.copy(recentInterlocutors = localStorage.toList())
            val blocked = InterlocutorAvatarBlockedIds.mergeBlockedAvatarIds(
                sessionAvatars = store.avatarsShownInSession(sessionKey),
                body = body,
                persistedConversationAvatarIds = emptyList(),
            )
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(i + 100))
            store.rememberAvatar(sessionKey, avatar.id)
            localStorage.add(0, RecentInterlocutorInfo(avatar.id, "Stub-$i"))
            afterCalls.add(Pick("Stub-$i", avatar.id, genderFor(avatar.id)))
        }

        println("BEFORE (failure shape: only previous avatar blocked, no session/localStorage — AIInterlocutorAvatarSelector.kt:23-32):")
        beforeCalls.forEachIndexed { i, p ->
            println("  ${i + 1}. ${p.name} | ${p.avatarId} | ${p.gender}")
        }
        println("  avatarIds: ${beforeCalls.map { it.avatarId }}")
        println()
        println("AFTER (early session remember + accumulating recentInterlocutors — ConversationAuxiliaryFacadeImpl.kt after select):")
        afterCalls.forEachIndexed { i, p ->
            println("  ${i + 1}. ${p.name} | ${p.avatarId} | ${p.gender}")
        }
        println("  avatarIds: ${afterCalls.map { it.avatarId }}")
        println("  distinct avatarIds: ${afterCalls.map { it.avatarId }.toSet().size}")
        println("--- END REGENERATE ---")
    }
}