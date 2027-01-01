package com.ord.features.conversation.services

import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import kotlin.random.Random

/**
 * Picks which avatar the learner will see before the LLM generates a matching name.
 *
 * [strictlyBlockedAvatarIds] (session + [com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest.excludeAvatarIds])
 * are hard exclusions while any other selectable avatar remains. [recentAvatarOrderMostRecentFirst]
 * (localStorage + DB) defines preference only: prefer avatars absent from the list, else the one
 * used longest ago (largest index). Never resets to a uniform random draw over the full pool.
 */
object AIInterlocutorAvatarSelector {
    fun selectAvatar(
        strictlyBlockedAvatarIds: Set<String>,
        recentAvatarOrderMostRecentFirst: List<String> = emptyList(),
        random: Random = Random.Default,
    ): ConversationAIBotAvatar {
        val strict = strictlyBlockedAvatarIds.normalizeIds()
        val recentOrder = recentAvatarOrderMostRecentFirst.normalizeIdsDedupe()
        val selectable = ConversationAIBotAvatar.getSelectableAvatars()

        var candidates = selectable.filterNot { it.matchesBlocked(strict) }

        if (candidates.isEmpty()) {
            val mostRecent = recentOrder.firstMostRecentSelectable(selectable)
                ?: strict.firstOrNull { id -> selectable.any { it.matchesId(id) } }
            candidates = selectable.filterNot { avatar ->
                mostRecent != null && avatar.matchesId(mostRecent)
            }
        }

        val bestPreference = candidates.maxOf { preferenceRank(it, recentOrder) }
        val tied = candidates.filter { preferenceRank(it, recentOrder) == bestPreference }
        return tied.random(random)
    }

    /** Higher = more preferred (never seen in recents beats seen; older recency beats newer). */
    internal fun preferenceRank(
        avatar: ConversationAIBotAvatar,
        recentOrderMostRecentFirst: List<String>,
    ): Int {
        val index = recentOrderMostRecentFirst.indexOfFirst { avatar.matchesId(it) }
        return if (index < 0) Int.MAX_VALUE else index
    }

    private fun List<String>.firstMostRecentSelectable(
        selectable: List<ConversationAIBotAvatar>,
    ): String? = firstOrNull { id -> selectable.any { it.matchesId(id) } }

    private fun Collection<String>.normalizeIds(): Set<String> = buildSet {
        for (raw in this@normalizeIds) {
            val normalized = raw.trim().uppercase()
            if (normalized.isNotEmpty()) {
                add(normalized)
            }
        }
    }

    private fun List<String>.normalizeIdsDedupe(): List<String> {
        val seen = LinkedHashSet<String>()
        return mapNotNull { raw ->
            val normalized = raw.trim().uppercase()
            if (normalized.isEmpty() || normalized in seen) {
                null
            } else {
                seen.add(normalized)
                normalized
            }
        }
    }

    private fun ConversationAIBotAvatar.matchesBlocked(blocked: Set<String>): Boolean =
        name.uppercase() in blocked || id.uppercase() in blocked

    private fun ConversationAIBotAvatar.matchesId(id: String): Boolean =
        id.uppercase() == this.id.uppercase() || id.uppercase() == name.uppercase()
}