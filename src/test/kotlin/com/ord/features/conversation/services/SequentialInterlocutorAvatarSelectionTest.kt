package com.ord.features.conversation.services

import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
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
    fun `deterministic pick uses lowest ordinal among non-blocked avatars`() {
        val recent = setOf("AVATAR_ALPHA")

        val selected = AIInterlocutorAvatarSelector.selectAvatar(recent)

        selected shouldBe ConversationAIBotAvatar.AVATAR_BETA
    }
}