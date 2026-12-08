package com.ord.core.ai_provider.timing

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class LoggingOpenAICallTimingRecorder : OpenAICallTimingRecorder {
    private val logger = LoggerFactory.getLogger(LoggingOpenAICallTimingRecorder::class.java)

    override fun record(timing: OpenAICallTiming) {
        logger.info(
            "OpenAI call operation={} model={} streamed={} ttft_ms={} total_ms={} input_tokens={} output_tokens={}",
            timing.operation,
            timing.model,
            timing.streamed,
            timing.timeToFirstTokenMillis ?: "-",
            timing.totalMillis,
            timing.inputTokens,
            timing.outputTokens,
        )
    }
}
