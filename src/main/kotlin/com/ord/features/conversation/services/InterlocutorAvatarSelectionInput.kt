package com.ord.features.conversation.services

import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest

/**
 * Inputs for [AIInterlocutorAvatarSelector]: strict blocks vs recency ordering.
 */
object InterlocutorAvatarSelectionInput {
    /**
     * Avatars that must not be chosen while any other selectable avatar remains eligible.
     * Covers the current create-flow picks ([sessionAvatars]) and the card on screen ([excludeAvatarIds]).
     */
    fun strictBlockedAvatarIds(
        sessionAvatars: Collection<String>,
        excludeAvatarIds: Collection<String>?,
    ): Set<String> = buildSet {
        sessionAvatars.forEach { add(it) }
        excludeAvatarIds?.forEach { add(it) }
    }

    /**
     * Most-recent-first avatar ids from the client and persisted conversations.
     * Used only for preference ordering, not as a hard block.
     */
    fun recentAvatarOrderMostRecentFirst(
        body: GenerateAIInterlocutorDataRequest,
        persistedConversationAvatarIds: Collection<String>,
    ): List<String> {
        val ordered = buildList {
            body.recentInterlocutors?.forEach { add(it.avatarId) }
            persistedConversationAvatarIds.forEach { add(it) }
        }
        val seen = LinkedHashSet<String>()
        val deduped = mutableListOf<String>()
        for (raw in ordered) {
            val normalized = raw.trim().uppercase()
            if (normalized.isNotEmpty() && normalized !in seen) {
                seen.add(normalized)
                deduped.add(normalized)
            }
        }
        return deduped
    }
}