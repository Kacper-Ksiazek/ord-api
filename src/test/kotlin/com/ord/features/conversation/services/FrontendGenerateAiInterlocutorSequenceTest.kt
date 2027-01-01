package com.ord.features.conversation.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.user.model.enums.Gender
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.api.requests.dto.RecentInterlocutorInfo
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.models.conversation.enums.ConversationType
import com.ord.features.conversation.repositories.InMemoryInterlocutorGenerationSessionRepository
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import java.util.UUID
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Replays [ord-frontend generate-ai-interlocutor.svelte] + [interlocutor-local-storage.ts]:
 * each success unshifts into localStorage; the next call sends the full list. The server session
 * must accumulate across logical dynos (separate store instances, shared DB in production).
 */
@DisplayName("Frontend generate-ai-interlocutor request sequence")
class FrontendGenerateAiInterlocutorSequenceTest {
    @Test
    fun `initial plus six regenerates yield eight distinct avatars and both genders without localStorage`() {
        val repository = InMemoryInterlocutorGenerationSessionRepository()
        val userId = UUID.randomUUID()
        val baseRequest = GenerateAIInterlocutorDataRequest(
            topic = "If you could travel anywhere, where would you go?",
            conversationType = ConversationType.SMALL_TALK,
            language = LanguageName.ENGLISH,
            additionalContext = null,
            recentInterlocutors = null,
        )

        val picks = replayFrontendSequence(
            userId = userId,
            baseRequest = baseRequest,
            generations = 7,
            localStorageWorks = false,
            repository = repository,
        )

        picks shouldHaveSize 7
        picks.toSet() shouldHaveSize 7
        picks.map { it.gender }.toSet() shouldBe setOf(Gender.MALE, Gender.FEMALE)
    }

    @Test
    fun `initial plus six regenerates with localStorage and multi dyno still no repeat until pool exhausted`() {
        val repository = InMemoryInterlocutorGenerationSessionRepository()
        val userId = UUID.randomUUID()
        val baseRequest = GenerateAIInterlocutorDataRequest(
            topic = "Have you seen any good movies lately?",
            conversationType = ConversationType.SMALL_TALK,
            language = LanguageName.ENGLISH,
        )

        val picks = replayFrontendSequence(
            userId = userId,
            baseRequest = baseRequest,
            generations = 7,
            localStorageWorks = true,
            repository = repository,
        )

        picks shouldHaveSize 7
        picks.distinct() shouldHaveSize 7
        picks.map { it.gender }.toSet() shouldBe setOf(Gender.MALE, Gender.FEMALE)
    }

    private fun replayFrontendSequence(
        userId: UUID,
        baseRequest: GenerateAIInterlocutorDataRequest,
        generations: Int,
        localStorageWorks: Boolean,
        repository: InMemoryInterlocutorGenerationSessionRepository,
    ): List<ConversationAIBotAvatar> {
        val localStorage = mutableListOf<RecentInterlocutorInfo>()
        val storeInstances = List(3) {
            AIInterlocutorGenerationSessionStore(repository = repository)
        }
        var dynoIndex = 0
        val picks = mutableListOf<ConversationAIBotAvatar>()

        repeat(generations) { seed ->
            val store = storeInstances[dynoIndex % storeInstances.size]
            dynoIndex++

            val request = baseRequest.copy(
                recentInterlocutors = if (localStorageWorks && localStorage.isNotEmpty()) {
                    localStorage.toList()
                } else {
                    null
                },
            )

            val blocked = store.avatarsShownInSession(userId, request).block()!!
            val mergedBlocked = buildSet {
                addAll(blocked)
                request.recentInterlocutors?.forEach { add(it.avatarId) }
            }
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(mergedBlocked, Random(seed + 9_001))
            store.rememberAvatar(userId, request, avatar.id).block()
            picks.add(avatar)

            if (localStorageWorks) {
                localStorage.add(0, RecentInterlocutorInfo(avatarId = avatar.id, name = "Stub-${avatar.id}"))
                if (localStorage.size > 10) {
                    localStorage.removeAt(localStorage.lastIndex)
                }
            }
        }

        return picks
    }
}