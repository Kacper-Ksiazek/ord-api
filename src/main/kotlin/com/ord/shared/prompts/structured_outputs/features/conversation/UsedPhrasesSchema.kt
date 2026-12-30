package com.ord.shared.prompts.structured_outputs.features.conversation

import com.ord.shared.prompts.structured_outputs.base.StructuredOutputTemplate

val usedPhrasesSchema = StructuredOutputTemplate(
    name = "conversation_find_used_phrases",
    schema = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "usedPhrases" to mapOf(
                "type" to "array",
                "description" to "Phrases from the list used in the message, copied exactly as listed",
                "items" to mapOf("type" to "string")
            )
        ),
        "required" to listOf("usedPhrases"),
        "additionalProperties" to false
    )
)
