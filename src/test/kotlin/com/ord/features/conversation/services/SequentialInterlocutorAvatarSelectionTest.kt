package com.ord.features.conversation.services

import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Simulates eight sequential interlocutor picks when the client appends each avatar to recentInterlocutors.
 */
@DisplayName("Sequential interlocutor avatar selection")
class SequentialInterlocutorAvatarSelectionTest {
    @Test
    fun `eight sequential picks with accumulating recent avatars are all unique until pool exhausted`() {
        val selectableCount = ConversationAIBotAvatar.getSelectableAvatars().size
        val recent = mutableSetOf<String>()
        val picked = mutableListOf<ConversationAIBotAvatar>()

        repeat(selectableCount) {
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(recent)
            picked.add(avatar)
            recent.add(avatar.id)
        }

        picked.toSet() shouldHaveSize selectableCount
    }

    @Test
    fun `random pick among non-blocked avatars is not the blocked one`() {
        val recent = setOf("AVATAR_ALPHA")
        val selected = AIInterlocutorAvatarSelector.selectAvatar(recent, Random(99))

        selected shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
    }
}