package com.ord.features.conversation.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.user.model.enums.Gender
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.api.requests.dto.RecentInterlocutorInfo
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.models.conversation.enums.ConversationType
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.UUID
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Interlocutor regenerate avatar selection")
class InterlocutorRegenerateAvatarSelectionTest {
    @Test
    fun `main regression — empty recent every call always picks AVATAR_ALPHA`() {
        val picks = (1..4).map { selectAvatarAsMergedOnMain(emptySet()) }

        picks.distinct() shouldBe listOf(ConversationAIBotAvatar.AVATAR_ALPHA)
    }

    @Test
    fun `strict block avoids excluded avatars when alternatives exist`() {
        val strict = setOf("AVATAR_ALPHA", "AVATAR_BETA", "AVATAR_GAMMA")
        repeat(20) { seed ->
            val selected = AIInterlocutorAvatarSelector.selectAvatar(strict, emptyList(), Random(seed + 500))
            selected shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
            selected shouldNotBe ConversationAIBotAvatar.AVATAR_BETA
            selected shouldNotBe ConversationAIBotAvatar.AVATAR_GAMMA
        }
    }

    @Test
    fun `ten regenerates with server session — first eight distinct and both genders`() {
        val store = AIInterlocutorGenerationSessionStore()
        val userId = UUID.randomUUID()
        val request = GenerateAIInterlocutorDataRequest(
            topic = "If you could travel anywhere, where would you go?",
            conversationType = ConversationType.SMALL_TALK,
            language = LanguageName.ENGLISH,
        )
        val sessionKey = store.generationSessionKey(userId, request)
        val picks = (1..10).map { seed ->
            val strict = InterlocutorAvatarSelectionInput.strictBlockedAvatarIds(
                sessionAvatars = store.avatarsShownInSession(sessionKey),
                excludeAvatarIds = null,
            )
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(strict, emptyList(), Random(seed + 1_000))
            store.rememberAvatar(sessionKey, avatar.id)
            avatar
        }

        picks shouldHaveSize 10
        picks.take(8).toSet() shouldHaveSize 8
        picks.toSet() shouldHaveSize 8
        val genders = picks.map { it.gender }.toSet()
        genders shouldBe setOf(Gender.MALE, Gender.FEMALE)
    }

    @Test
    fun `frontend localStorage and session strict yield unique avatars until pool exhausted`() {
        val sessionStorage = mutableListOf<RecentInterlocutorInfo>()
        val sessionStrict = linkedSetOf<String>()
        val picks = mutableListOf<ConversationAIBotAvatar>()

        repeat(8) {
            val body = GenerateAIInterlocutorDataRequest(
                topic = "t",
                conversationType = ConversationType.SMALL_TALK,
                language = LanguageName.ENGLISH,
                recentInterlocutors = sessionStorage.toList(),
            )
            val strict = InterlocutorAvatarSelectionInput.strictBlockedAvatarIds(
                sessionAvatars = sessionStrict,
                excludeAvatarIds = null,
            )
            val order = InterlocutorAvatarSelectionInput.recentAvatarOrderMostRecentFirst(
                body = body,
                persistedConversationAvatarIds = emptyList(),
            )
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(strict, order, Random(it + 100))
            picks.add(avatar)
            sessionStrict.add(avatar.id)
            sessionStorage.add(0, RecentInterlocutorInfo(avatarId = avatar.id, name = "Stub ${avatar.id}"))
        }

        picks.toSet() shouldHaveSize 8
    }

    @Test
    fun `excludeAvatarIds blocks currently shown card when localStorage is empty`() {
        val first = AIInterlocutorAvatarSelector.selectAvatar(emptySet(), emptyList(), Random(7))

        val second = AIInterlocutorAvatarSelector.selectAvatar(
            strictlyBlockedAvatarIds = setOf(first.id),
            recentAvatarOrderMostRecentFirst = emptyList(),
            random = Random(8),
        )

        second shouldNotBe first
    }

    private fun selectAvatarAsMergedOnMain(recentAvatarIds: Set<String>): ConversationAIBotAvatar {
        val blockedIds = recentAvatarIds.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        val candidates = ConversationAIBotAvatar.getSelectableAvatars()
            .filter { avatar ->
                avatar.name !in blockedIds && avatar.id.uppercase() !in blockedIds
            }
        return candidates.minBy { it.ordinal }
    }
}