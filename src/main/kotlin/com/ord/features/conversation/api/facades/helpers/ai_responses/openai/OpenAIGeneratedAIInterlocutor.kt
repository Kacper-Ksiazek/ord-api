package com.ord.features.conversation.api.facades.helpers.ai_responses.openai

/**
 * Intermediate DTO for OpenAI structured outputs when generating an AI interlocutor **name**.
 *
 * Avatar selection is performed server-side before the LLM call; this response contains only the name.
 */
data class OpenAIGeneratedAIInterlocutor(
    val name: String,
)