package com.ord.shared.prompts.structured_outputs.features.games

import com.ord.shared.prompts.structured_outputs.base.StructuredOutputTemplate

val conversationRoundGenerateSchema = StructuredOutputTemplate(
    name = "game_conversation_round_generate",
    schema = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "sayItBetter" to mapOf(
                "type" to "object",
                "description" to "A plain sentence of the student and its better version",
                "properties" to mapOf(
                    "sentenceNumber" to mapOf(
                        "type" to "integer",
                        "description" to "Number of the chosen sentence, 0 when none fits"
                    ),
                    "betterVersion" to mapOf(
                        "type" to "string",
                        "description" to "The same thought as a C1-C2 speaker would say it, empty when sentenceNumber is 0"
                    )
                ),
                "required" to listOf("sentenceNumber", "betterVersion"),
                "additionalProperties" to false
            ),
            "sameRule" to mapOf(
                "type" to "object",
                "description" to "A new situation in which the student uses a rule they broke before",
                "properties" to mapOf(
                    "mistakeNumber" to mapOf(
                        "type" to "integer",
                        "description" to "Number of the chosen mistake, 0 when none fits"
                    ),
                    "rule" to mapOf(
                        "type" to "string",
                        "description" to "The rule in one line, in the generative content language, empty when mistakeNumber is 0"
                    ),
                    "situation" to mapOf(
                        "type" to "string",
                        "description" to "What to write one sentence about, in the learned language, empty when mistakeNumber is 0"
                    ),
                    "exampleAnswer" to mapOf(
                        "type" to "string",
                        "description" to "A natural C1-C2 sentence that fits the situation and uses the rule, empty when mistakeNumber is 0"
                    )
                ),
                "required" to listOf("mistakeNumber", "rule", "situation", "exampleAnswer"),
                "additionalProperties" to false
            )
        ),
        "required" to listOf("sayItBetter", "sameRule"),
        "additionalProperties" to false
    )
)
