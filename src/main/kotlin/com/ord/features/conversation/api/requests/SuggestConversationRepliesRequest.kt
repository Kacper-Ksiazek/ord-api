package com.ord.features.conversation.api.requests

import java.util.UUID

/**
 * Request for ideas on how the learner can continue the conversation.
 */
data class SuggestConversationRepliesRequest(
    val conversationId: UUID
)
