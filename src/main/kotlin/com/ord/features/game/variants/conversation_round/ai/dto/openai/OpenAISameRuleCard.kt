package com.ord.features.game.variants.conversation_round.ai.dto.openai

/** @property mistakeNumber Position on the list in the prompt, starting from 1. 0 means that no mistake fits. */
data class OpenAISameRuleCard(
    val mistakeNumber: Int,
    val rule: String,
    val situation: String,
    val exampleAnswer: String
)
