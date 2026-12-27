package com.ord.features.conversation.api.facades.helpers.ai_responses

/**
 * @property idea Short description of the direction, in the learner's explanation language
 * @property message Ready-to-send message in the language being learned
 */
data class SuggestedConversationReply(
    val idea: String,
    val message: String
)
