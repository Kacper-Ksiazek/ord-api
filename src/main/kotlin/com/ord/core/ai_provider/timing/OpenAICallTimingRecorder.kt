package com.ord.core.ai_provider.timing

/**
 * Receives the latency of every successful OpenAI call made by `OpenAIAPIClientServiceImpl`.
 * All recorder beans are called; implementations must be cheap and must not block.
 */
fun interface OpenAICallTimingRecorder {
    fun record(timing: OpenAICallTiming)
}
