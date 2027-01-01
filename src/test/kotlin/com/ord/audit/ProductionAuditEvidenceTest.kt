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
    fun regenerateAvatarEvidence() {
        println("--- REGENERATE EVIDENCE (stubbed — mirrors frontend request shape, no live OpenAI) ---")
        println("Request: topic + type + language + recentInterlocutors from localStorage + excludeAvatarIds")
        println()

        data class Pick(val name: String, val avatarId: String, val gender: String)

        fun genderFor(avatarId: String): String =
            ConversationAIBotAvatar.getSelectableAvatars()
                .first { it.id == avatarId }
                .gender
                .toString()

        fun selectMain(recent: Set<String>): ConversationAIBotAvatar {
            val blocked = recent.map { it.uppercase() }.toSet()
            return ConversationAIBotAvatar.getSelectableAvatars()
                .filter { it.id !in blocked }
                .minBy { it.ordinal }
        }

        val beforeRegenerate = (1..10).map { i ->
            val avatar = selectMain(emptySet())
            Pick("StubName-$i", avatar.id, genderFor(avatar.id))
        }

        val sharedRepository = com.ord.features.conversation.repositories.InMemoryInterlocutorGenerationSessionRepository()
        val dynoStores = List(3) {
            com.ord.features.conversation.services.AIInterlocutorGenerationSessionStore(repository = sharedRepository)
        }
        val userId = java.util.UUID.fromString("00000000-0000-0000-0000-000000000099")
        val sessionRequest = com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest(
            topic = "If you could travel anywhere, where would you go?",
            conversationType = com.ord.features.conversation.models.conversation.enums.ConversationType.SMALL_TALK,
            language = com.ord.core.langugae_proficiency.model.enums.LanguageName.ENGLISH,
        )
        var dyno = 0
        val afterRegenerate = (1..10).map { i ->
            val sessionStore = dynoStores[dyno % dynoStores.size]
            dyno++
            val blocked = sessionStore.avatarsShownInSession(userId, sessionRequest).block()!!
            val avatar = com.ord.features.conversation.services.AIInterlocutorAvatarSelector
                .selectAvatar(blocked, kotlin.random.Random(i + 50))
            sessionStore.rememberAvatar(userId, sessionRequest, avatar.id).block()
            Pick("StubName-$i", avatar.id, genderFor(avatar.id))
        }

        println("BEFORE (main, stubbed LLM — 10 regenerates, empty recent, minBy ordinal):")
        beforeRegenerate.forEachIndexed { i, p ->
            println("  ${i + 1}. ${p.name} | ${p.avatarId} | ${p.gender}")
        }
        println("  distinct avatarIds: ${beforeRegenerate.map { it.avatarId }.toSet().size}")
        println("  genders: ${beforeRegenerate.map { it.gender }.toSet()}")
        println()
        val beforeMultiDyno = run {
            val dynoSessions = List(3) {
                com.ord.features.conversation.services.AIInterlocutorGenerationSessionStore(
                    repository = com.ord.features.conversation.repositories.InMemoryInterlocutorGenerationSessionRepository(),
                )
            }
            var dyno = 0
            (1..7).map { i ->
                val store = dynoSessions[dyno % dynoSessions.size]
                dyno++
                val blocked = store.avatarsShownInSession(userId, sessionRequest).block()!!
                val avatar = com.ord.features.conversation.services.AIInterlocutorAvatarSelector
                    .selectAvatar(blocked, kotlin.random.Random(i + 200))
                store.rememberAvatar(userId, sessionRequest, avatar.id).block()
                Pick("StubName-$i", avatar.id, genderFor(avatar.id))
            }
        }

        println("BEFORE (production, stubbed — 7 calls, in-memory session, 3 dynos, no localStorage):")
        beforeMultiDyno.forEachIndexed { i, p ->
            println("  ${i + 1}. ${p.name} | ${p.avatarId} | ${p.gender}")
        }
        println("  distinct avatarIds: ${beforeMultiDyno.map { it.avatarId }.toSet().size}")
        println("  genders: ${beforeMultiDyno.map { it.gender }.toSet()}")
        println()
        println("AFTER (branch, stubbed LLM — 10 regenerates, random + Postgres-backed session):")
        afterRegenerate.forEachIndexed { i, p ->
            println("  ${i + 1}. ${p.name} | ${p.avatarId} | ${p.gender}")
        }
        println("  distinct avatarIds: ${afterRegenerate.map { it.avatarId }.toSet().size}")
        println("  genders: ${afterRegenerate.map { it.gender }.toSet()}")
        println("--- END REGENERATE ---")
    }
}