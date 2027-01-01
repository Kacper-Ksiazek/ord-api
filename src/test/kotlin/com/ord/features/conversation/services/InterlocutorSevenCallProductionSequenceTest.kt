package com.ord.features.conversation.services

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.api.requests.dto.RecentInterlocutorInfo
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.models.conversation.enums.ConversationType
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.UUID
import kotlin.random.Random
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Replays the production create-flow sequence: 1 initial + 6 regenerates (7 POSTs).
 *
 * Request shape matches [ord-frontend generate-ai-interlocutor.svelte]:
 * `recentInterlocutors: getRecentInterlocutorsFromLocalStorage()` updated via unshift after each success.
 */
@DisplayName("Seven-call production interlocutor sequence")
class InterlocutorSevenCallProductionSequenceTest {
  @Test
  fun `accumulating localStorage blocks AVATAR_ALPHA from call 3 onward even without session store`() {
    val localStorage = mutableListOf<RecentInterlocutorInfo>()
    val picks = mutableListOf<ConversationAIBotAvatar>()

    repeat(7) { callIndex ->
      val body = request(recentInterlocutors = localStorage.toList())
      val blocked = InterlocutorAvatarBlockedIds.mergeBlockedAvatarIds(
          sessionAvatars = emptySet(),
          body = body,
          persistedConversationAvatarIds = emptyList(),
      )
      val avatar = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(callIndex + 42))
      picks.add(avatar)
      localStorage.add(0, RecentInterlocutorInfo(avatarId = avatar.id, name = "Name-$callIndex"))
    }

    picks[2] shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
    picks[4] shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
    picks[6] shouldNotBe ConversationAIBotAvatar.AVATAR_ALPHA
  }

  @Test
  fun `only previous avatar blocked allows AVATAR_ALPHA on call 3 as in production`() {
    val alphaReturnsOnThirdCall = (0 until 200_000).any { baseSeed ->
      var previous: ConversationAIBotAvatar? = null
      val picks = mutableListOf<ConversationAIBotAvatar>()
      repeat(3) { callIndex ->
        val blocked = if (previous != null) setOf(previous!!.id) else emptySet()
        val avatar = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(baseSeed + callIndex))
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
      val blocked = InterlocutorAvatarBlockedIds.mergeBlockedAvatarIds(
          sessionAvatars = store.avatarsShownInSession(sessionKey),
          body = body,
          persistedConversationAvatarIds = emptyList(),
      )
      val avatar = AIInterlocutorAvatarSelector.selectAvatar(blocked, Random(callIndex + 100))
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