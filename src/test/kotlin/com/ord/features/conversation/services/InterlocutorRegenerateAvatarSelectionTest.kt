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
import io.kotest.matchers.shouldNotBe
import java.util.UUID
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Mirrors [ord-frontend generate-ai-interlocutor.svelte]:
 * recentInterlocutors from localStorage + optional excludeAvatarIds for the card on screen.
 */
@DisplayName("Interlocutor regenerate avatar selection")
class InterlocutorRegenerateAvatarSelectionTest {
    @Test
    fun `main regression — empty recent every call always picks AVATAR_ALPHA`() {
        val picks = (1..4).map { selectAvatarAsMergedOnMain(emptySet()) }

        picks.distinct() shouldBe listOf(ConversationAIBotAvatar.AVATAR_ALPHA)
    }

    @Test
    fun `PR 198 — avoids blocked recent avatars when another selectable exists`() {
        val recent = setOf("AVATAR_ALPHA", "AVATAR_BETA", "AVATAR_GAMMA")
        repeat(20) { seed ->
            val selected = AIInterlocutorAvatarSelector.selectAvatar(recent, Random(seed + 500))
            selected shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
            selected shouldNotBe ConversationAIBotAvatar.AVATAR_BETA
            selected shouldNotBe ConversationAIBotAvatar.AVATAR_GAMMA
        }
    }

    @Test
    fun `ten regenerates with server session — first eight distinct and both genders`() {
        val store = AIInterlocutorGenerationSessionStore(
            repository = InMemoryInterlocutorGenerationSessionRepository(),
        )
        val userId = UUID.randomUUID()
        val request = GenerateAIInterlocutorDataRequest(
            topic = "If you could travel anywhere, where would you go?",
            conversationType = ConversationType.SMALL_TALK,
            language = LanguageName.ENGLISH,
        )
        val picks = (1..10).map { seed ->
            val blocked = store.avatarsShownInSession(userId, request).block()!!
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(seed + 1_000))
            store.rememberAvatar(userId, request, avatar.id).block()
            avatar
        }

        picks shouldHaveSize 10
        picks.take(8).toSet() shouldHaveSize 8
        picks.toSet() shouldHaveSize 8
        val genders = picks.map { it.gender }.toSet()
        genders shouldBe setOf(Gender.MALE, Gender.FEMALE)
    }

    @Test
    fun `frontend localStorage accumulation yields unique avatars until pool exhausted`() {
        val sessionStorage = mutableListOf<RecentInterlocutorInfo>()
        val picks = mutableListOf<ConversationAIBotAvatar>()

        repeat(8) {
            val blocked = buildBlockedAvatarIds(
                localStorage = sessionStorage,
                currentlyShownAvatarId = null,
            )
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(it + 100))
            picks.add(avatar)
            sessionStorage.add(0, RecentInterlocutorInfo(avatarId = avatar.id, name = "Stub ${avatar.id}"))
        }

        picks.toSet() shouldHaveSize 8
    }

    @Test
    fun `excludeAvatarIds blocks currently shown card when localStorage is empty`() {
        val first = AIInterlocutorAvatarSelector.selectAvatar(emptySet(), Random(7))

        val blocked = buildBlockedAvatarIds(
            localStorage = emptyList(),
            currentlyShownAvatarId = first.id,
        )
        val second = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(8))

        second shouldNotBe first
    }

    /** PR #199 on main: lowest ordinal among eligible avatars. */
    private fun selectAvatarAsMergedOnMain(recentAvatarIds: Set<String>): ConversationAIBotAvatar {
        val blockedIds = recentAvatarIds.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        val candidates = ConversationAIBotAvatar.getSelectableAvatars()
            .filter { avatar ->
                avatar.name !in blockedIds && avatar.id.uppercase() !in blockedIds
            }
        return candidates.minBy { it.ordinal }
    }

    companion object {
        fun buildBlockedAvatarIds(
            localStorage: List<RecentInterlocutorInfo>,
            currentlyShownAvatarId: String?,
            persistedConversations: List<String> = emptyList(),
        ): Set<String> = buildSet {
            currentlyShownAvatarId?.let { add(it) }
            localStorage.forEach { add(it.avatarId) }
            persistedConversations.forEach { add(it) }
        }
    }
}