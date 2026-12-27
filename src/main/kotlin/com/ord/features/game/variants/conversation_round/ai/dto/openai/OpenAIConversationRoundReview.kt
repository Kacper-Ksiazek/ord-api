package com.ord.features.game.variants.conversation_round.ai.dto.openai

import com.ord.features.game.variants.shared.enums.WordAnswerScore

data class OpenAIConversationRoundReview(
    val score: WordAnswerScore,
    val feedback: String
)
