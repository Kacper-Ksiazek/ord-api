package com.ord.features.conversation.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.api.requests.dto.RecentInterlocutorInfo
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.models.conversation.enums.ConversationType
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.UUID
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Seven-call production interlocutor sequence")
class InterlocutorSevenCallProductionSequenceTest {
  @Test
  fun `accumulating localStorage with session strict avoids back-to-back`() {
    val localStorage = mutableListOf<RecentInterlocutorInfo>()
    val sessionStrict = linkedSetOf<String>()
    val picks = mutableListOf<ConversationAIBotAvatar>()

    repeat(7) { callIndex ->
      val body = request(recentInterlocutors = localStorage.toList())
      val strict = InterlocutorAvatarSelectionInput.strictBlockedAvatarIds(
          sessionAvatars = sessionStrict,
          excludeAvatarIds = null,
      )
      val order = InterlocutorAvatarSelectionInput.recentAvatarOrderMostRecentFirst(
          body = body,
          persistedConversationAvatarIds = emptyList(),
      )
      val avatar = AIInterlocutorAvatarSelector.selectAvatar(strict, order, Random(callIndex + 42))
      picks.add(avatar)
      sessionStrict.add(avatar.id)
      localStorage.add(0, RecentInterlocutorInfo(avatarId = avatar.id, name = "Name-$callIndex"))
    }

    picks.zipWithNext { previous, next -> next shouldNotBe previous }
  }

  @Test
  fun `legacy strict of only previous id allows AVATAR_ALPHA on call 3`() {
    val alphaReturnsOnThirdCall = (0 until 200_000).any { baseSeed ->
      var previous: ConversationAIBotAvatar? = null
      val picks = mutableListOf<ConversationAIBotAvatar>()
      repeat(3) { callIndex ->
        val strict = if (previous != null) setOf(previous!!.id) else emptySet()
        val avatar = AIInterlocutorAvatarSelector.selectAvatar(strict, emptyList(), Random(baseSeed + callIndex))
        picks.add(avatar)
        previous = avatar
      }
      picks[0] == ConversationAIBotAvatar.AVATAR_ALPHA &&
          picks[1] == ConversationAIBotAvatar.AVATAR_BETA &&
          picks[2] == ConversationAIBotAvatar.AVATAR_ALPHA
    }
    alphaReturnsOnThirdCall shouldBe true
  }

  @Test
  fun `remember immediately after select gives seven distinct avatars without relying on localStorage`() {
    val store = AIInterlocutorGenerationSessionStore()
    val userId = UUID.fromString("22222222-2222-2222-2222-222222222222")
    val sessionKey = store.generationSessionKey(userId, baseRequest())
    val picks = mutableListOf<ConversationAIBotAvatar>()

    repeat(7) { callIndex ->
      val body = request(recentInterlocutors = emptyList())
      val strict = InterlocutorAvatarSelectionInput.strictBlockedAvatarIds(
          sessionAvatars = store.avatarsShownInSession(sessionKey),
          excludeAvatarIds = body.excludeAvatarIds,
      )
      val order = InterlocutorAvatarSelectionInput.recentAvatarOrderMostRecentFirst(
          body = body,
          persistedConversationAvatarIds = emptyList(),
      )
      val avatar = AIInterlocutorAvatarSelector.selectAvatar(strict, order, Random(callIndex + 100))
      store.rememberAvatar(sessionKey, avatar.id)
      picks.add(avatar)
    }

    picks.toSet().size shouldBe 7
  }

  private fun baseRequest() = GenerateAIInterlocutorDataRequest(
      topic = "If you could travel anywhere, where would you go?",
      conversationType = ConversationType.SMALL_TALK,
      language = LanguageName.ENGLISH,
  )

  private fun request(recentInterlocutors: List<RecentInterlocutorInfo>) =
      baseRequest().copy(recentInterlocutors = recentInterlocutors)
}