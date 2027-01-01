package com.ord.features.conversation.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.api.requests.dto.RecentInterlocutorInfo
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.models.conversation.enums.ConversationType
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Production regression: merging all eight avatar ids into one blocked set triggered
 * [AIInterlocutorAvatarSelector] full-pool fallback (old lines 28–30).
 */
@DisplayName("Interlocutor strict block vs recents ordering")
class InterlocutorStrictVsOrderingSelectionTest {
    @Test
    fun `eight regenerates with all eight in recents and growing excludeAvatarIds stay distinct`() {
        val allIds = ConversationAIBotAvatar.getSelectableAvatars().map { it.id }
        val recentList = allIds.mapIndexed { index, id ->
            RecentInterlocutorInfo(avatarId = id, name = "n$index")
        }

        val sessionStrict = linkedSetOf<String>()
        val excludeStrict = linkedSetOf<String>()
        val picks = mutableListOf<ConversationAIBotAvatar>()

        repeat(8) { callIndex ->
            val body = baseRequest().copy(
                recentInterlocutors = recentList,
                excludeAvatarIds = excludeStrict.toList(),
            )
            val strict = InterlocutorAvatarSelectionInput.strictBlockedAvatarIds(
                sessionAvatars = sessionStrict,
                excludeAvatarIds = body.excludeAvatarIds,
            )
            val order = InterlocutorAvatarSelectionInput.recentAvatarOrderMostRecentFirst(
                body = body,
                persistedConversationAvatarIds = emptyList(),
            )
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(strict, order, Random(callIndex + 2_000))
            picks.add(avatar)
            sessionStrict.add(avatar.id)
            excludeStrict.add(avatar.id)
        }

        picks shouldHaveSize 8
        picks.toSet() shouldHaveSize 8
    }

    @Test
    fun `full recents covering all eight with session remember never repeats back-to-back`() {
        val allIds = ConversationAIBotAvatar.getSelectableAvatars().map { it.id }
        val recentList = allIds.mapIndexed { index, id ->
            RecentInterlocutorInfo(avatarId = id, name = "n$index")
        }
        val sessionStrict = linkedSetOf<String>()
        val picks = mutableListOf<ConversationAIBotAvatar>()

        repeat(8) { callIndex ->
            val body = baseRequest().copy(
                recentInterlocutors = recentList,
                excludeAvatarIds = null,
            )
            val strict = InterlocutorAvatarSelectionInput.strictBlockedAvatarIds(
                sessionAvatars = sessionStrict,
                excludeAvatarIds = body.excludeAvatarIds,
            )
            val order = InterlocutorAvatarSelectionInput.recentAvatarOrderMostRecentFirst(
                body = body,
                persistedConversationAvatarIds = emptyList(),
            )
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(strict, order, Random(callIndex + 3_000))
            picks.add(avatar)
            sessionStrict.add(avatar.id)
        }

        picks.zipWithNext { previous, next ->
            next shouldNotBe previous
        }
    }

    @Test
    fun `legacy merge blocking all eight then full-pool fallback allows back-to-back repeats`() {
        val allIds = ConversationAIBotAvatar.getSelectableAvatars().map { it.id }.toSet()
        val hasBackToBack = (0 until 200).any { seed ->
            val picks = (1..8).map { selectAvatarLegacyMergedBlock(allIds, Random(seed * 11 + it)) }
            picks.zipWithNext().any { (first, second) -> first == second }
        }
        hasBackToBack shouldBe true
    }

    private fun baseRequest() = GenerateAIInterlocutorDataRequest(
        topic = "Travel",
        conversationType = ConversationType.SMALL_TALK,
        language = LanguageName.ENGLISH,
    )

    /** Mirrors pre-#203 merged block set + full-pool fallback at AIInterlocutorAvatarSelector.kt:28-30. */
    private fun selectAvatarLegacyMergedBlock(
        mergedBlocked: Set<String>,
        random: Random,
    ): ConversationAIBotAvatar {
        val blocked = mergedBlocked.map { it.uppercase() }.toSet()
        var candidates = ConversationAIBotAvatar.getSelectableAvatars()
            .filter { it.id.uppercase() !in blocked }
        if (candidates.isEmpty()) {
            candidates = ConversationAIBotAvatar.getSelectableAvatars()
        }
        return candidates.random(random)
    }
}