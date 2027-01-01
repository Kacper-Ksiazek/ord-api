package com.ord.features.conversation.services

import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldNotBe
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Sequential interlocutor avatar selection")
class SequentialInterlocutorAvatarSelectionTest {
    @Test
    fun `eight sequential picks with session strict and recent ordering are all unique`() {
        val selectableCount = ConversationAIBotAvatar.getSelectableAvatars().size
        val sessionStrict = linkedSetOf<String>()
        val recentOrder = mutableListOf<String>()
        val picked = mutableListOf<ConversationAIBotAvatar>()

        repeat(selectableCount) {
            val avatar = AIInterlocutorAvatarSelector.selectAvatar(sessionStrict, recentOrder, Random(it))
            picked.add(avatar)
            sessionStrict.add(avatar.id)
            recentOrder.add(0, avatar.id)
        }

        picked.toSet() shouldHaveSize selectableCount
    }

    @Test
    fun `strict block prevents picking the blocked id`() {
        val strict = setOf("AVATAR_ALPHA")
        val selected = AIInterlocutorAvatarSelector.selectAvatar(strict, emptyList(), Random(99))

        selected shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
    }
}