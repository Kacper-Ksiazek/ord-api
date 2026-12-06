package com.ord.core.ai_provider.timing

/**
 * Latency of one successful OpenAI HTTP call (a retried attempt is measured on its own).
 *
 * @property timeToFirstTokenMillis time until the first output text delta; `null` for non-streamed calls,
 * which return the whole response at once.
 * @property totalMillis time until the full response (or `response.completed` event) arrived.
 */
data class OpenAICallTiming(
    val operation: String,
    val model: String,
    val streamed: Boolean,
    val timeToFirstTokenMillis: Long?,
    val totalMillis: Long,
    val inputTokens: Int,
    val outputTokens: Int,
)
