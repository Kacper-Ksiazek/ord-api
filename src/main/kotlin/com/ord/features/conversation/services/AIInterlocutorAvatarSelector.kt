package com.ord.features.conversation.services

import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import kotlin.random.Random

/**
 * Picks which avatar the learner will see before the LLM generates a matching name.
 * Avatar IDs from recent interlocutors are avoided when possible so regeneration stays varied.
 */
object AIInterlocutorAvatarSelector {
    fun selectAvatar(
        recentAvatarIds: Set<String>,
        random: Random = Random.Default,
    ): ConversationAIBotAvatar {
        val blockedIds = recentAvatarIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapTo(mutableSetOf()) { it.uppercase() }

        var candidates = ConversationAIBotAvatar.getSelectableAvatars()
            .filter { avatar ->
                avatar.name !in blockedIds && avatar.id.uppercase() !in blockedIds
            }

        if (candidates.isEmpty()) {
            candidates = ConversationAIBotAvatar.getSelectableAvatars()
        }

        // Deterministic: stable ordering avoids random duplicate avatars when the client sends
        // the same recent set (e.g. parallel suggest calls). Clients should still append each
        // pick to recentInterlocutors between sequential regenerations.
        return candidates.minBy { it.ordinal }
    }
}