package com.ord.shared.prompts.structured_outputs.features.conversation

import com.ord.shared.prompts.structured_outputs.base.StructuredOutputTemplate

val generatedAIInterlocutorNameSchema = StructuredOutputTemplate(
    name = "ai_interlocutor_name_generate",
    schema = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "name" to mapOf(
                "type" to "string",
                "description" to (
                    "A culturally appropriate full name for the AI interlocutor " +
                        "(with optional titles like Dr. or Prof. when appropriate). " +
                        "Must match the selected avatar gender provided in the prompt."
                    )
            ),
        ),
        "required" to listOf("name"),
        "additionalProperties" to false
    )
)