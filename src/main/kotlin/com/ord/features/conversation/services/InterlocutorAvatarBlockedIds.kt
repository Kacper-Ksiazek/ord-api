package com.ord.features.conversation.services

import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
/**
 * Same blocked-avatar merge as [com.ord.features.conversation.api.facades.impl.ConversationAuxiliaryFacadeImpl]
 * when choosing an interlocutor avatar (keep in sync with that call site).
 */
object InterlocutorAvatarBlockedIds {
    fun mergeBlockedAvatarIds(
        sessionAvatars: Set<String>,
        body: GenerateAIInterlocutorDataRequest,
        persistedConversationAvatarIds: Collection<String>,
    ): Set<String> = buildSet {
        addAll(sessionAvatars)
        body.excludeAvatarIds?.forEach { add(it) }
        body.recentInterlocutors?.forEach { add(it.avatarId) }
        persistedConversationAvatarIds.forEach { add(it) }
    }
}