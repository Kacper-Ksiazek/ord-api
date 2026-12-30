package com.ord.shared.prompts.structured_outputs.features.games

import com.ord.features.game.variants.shared.enums.WordAnswerScore
import com.ord.shared.prompts.structured_outputs.base.StructuredOutputTemplate

val conversationRoundReviewSchema = StructuredOutputTemplate(
    name = "game_conversation_round_review",
    schema = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "score" to mapOf(
                "type" to "string",
                "enum" to WordAnswerScore.entries,
                "description" to "How well the answer does what the task asks for"
            ),
            "feedback" to mapOf(
                "type" to "string",
                "description" to "1-2 short, encouraging sentences to the student, in the generative content language"
            )
        ),
        "required" to listOf("score", "feedback"),
        "additionalProperties" to false
    )
)
