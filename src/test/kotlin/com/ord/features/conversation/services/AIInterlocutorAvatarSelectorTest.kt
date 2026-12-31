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
  fun `selectAvatar avoids recently used avatar ids when alternatives exist`() {
    val recent = setOf("AVATAR_ALPHA", "AVATAR_BETA", "AVATAR_GAMMA")
    val fixedRandom = Random(0)

    val selected = AIInterlocutorAvatarSelector.selectAvatar(recent, fixedRandom)

    selected shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
    selected shouldNotBe ConversationAIBotAvatar.AVATAR_BETA
    selected shouldNotBe ConversationAIBotAvatar.AVATAR_GAMMA
    ConversationAIBotAvatar.getSelectableAvatars() shouldContain selected
  }

  @Test
  fun `selectAvatar falls back to full pool when every selectable avatar was recent`() {
    val allSelectable = ConversationAIBotAvatar.getSelectableAvatars()
    val recent = allSelectable.map { it.id }.toSet()

    val selected = AIInterlocutorAvatarSelector.selectAvatar(recent, Random(1))

    allSelectable shouldContain selected
  }

  @Test
  fun `selectAvatar never returns AVATAR_DEFAULT`() {
    repeat(50) { seed ->
      val selected = AIInterlocutorAvatarSelector.selectAvatar(emptySet(), Random(seed))
      selected shouldNotBe ConversationAIBotAvatar.AVATAR_DEFAULT
    }
  }
}