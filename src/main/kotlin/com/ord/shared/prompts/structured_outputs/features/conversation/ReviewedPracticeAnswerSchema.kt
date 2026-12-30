package com.ord.shared.prompts.structured_outputs.features.conversation

import com.ord.shared.prompts.structured_outputs.base.StructuredOutputTemplate

val reviewedPracticeAnswerSchema = StructuredOutputTemplate(
    name = "conversation_review_practice_answer",
    schema = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "accepted" to mapOf(
                "type" to "boolean",
                "description" to "True when the learner's version is correct and keeps the intended meaning"
            ),
            "feedback" to mapOf(
                "type" to "string",
                "description" to "1-2 sentences about the learner's version, in the generative content language"
            )
        ),
        "required" to listOf("accepted", "feedback"),
        "additionalProperties" to false
    )
)
