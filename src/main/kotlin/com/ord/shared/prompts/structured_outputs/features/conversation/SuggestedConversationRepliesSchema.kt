package com.ord.shared.prompts.structured_outputs.features.conversation

import com.ord.shared.prompts.structured_outputs.base.StructuredOutputTemplate

val suggestedConversationRepliesSchema = StructuredOutputTemplate(
    name = "conversation_suggest_replies",
    schema = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "replies" to mapOf(
                "type" to "array",
                "description" to "Different ways for the learner to continue the conversation",
                "items" to mapOf(
                    "type" to "object",
                    "properties" to mapOf(
                        "idea" to mapOf(
                            "type" to "string",
                            "description" to "The direction in 2-5 words, in the generative content language"
                        ),
                        "message" to mapOf(
                            "type" to "string",
                            "description" to "A ready-to-send message in the language being learned"
                        )
                    ),
                    "required" to listOf("idea", "message"),
                    "additionalProperties" to false
                )
            )
        ),
        "required" to listOf("replies"),
        "additionalProperties" to false
    )
)
