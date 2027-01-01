package com.ord.features.conversation.services

import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("AIInterlocutorAvatarSelector")
class AIInterlocutorAvatarSelectorTest {
  @Test
  fun `strict block excludes ids while other selectables remain`() {
    val strict = setOf("AVATAR_ALPHA", "AVATAR_BETA", "AVATAR_GAMMA")
    val recentOrder = listOf("AVATAR_DELTA", "AVATAR_ALPHA")

    val selected = AIInterlocutorAvatarSelector.selectAvatar(strict, recentOrder, Random(0))

    selected shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
    selected shouldNotBe ConversationAIBotAvatar.AVATAR_BETA
    selected shouldNotBe ConversationAIBotAvatar.AVATAR_GAMMA
    ConversationAIBotAvatar.getSelectableAvatars() shouldContain selected
  }

  @Test
  fun `when strict blocks all eight prefers least recent in order not uniform full pool`() {
    val all = ConversationAIBotAvatar.getSelectableAvatars().map { it.id }
    val strict = all.toSet()
    val recentOrder = all

    repeat(20) { seed ->
      val selected = AIInterlocutorAvatarSelector.selectAvatar(strict, recentOrder, Random(seed))
      selected.id shouldBe recentOrder.last()
    }
  }

  @Test
  fun `selectAvatar never returns AVATAR_DEFAULT`() {
    repeat(50) { seed ->
      val selected = AIInterlocutorAvatarSelector.selectAvatar(emptySet(), emptyList(), Random(seed))
      selected shouldNotBe ConversationAIBotAvatar.AVATAR_DEFAULT
    }
  }
}