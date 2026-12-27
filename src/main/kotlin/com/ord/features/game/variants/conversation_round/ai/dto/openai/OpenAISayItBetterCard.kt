package com.ord.features.game.variants.conversation_round.ai.dto.openai

/** @property sentenceNumber Position on the list in the prompt, starting from 1. 0 means that no sentence fits. */
data class OpenAISayItBetterCard(
    val sentenceNumber: Int,
    val betterVersion: String
)
