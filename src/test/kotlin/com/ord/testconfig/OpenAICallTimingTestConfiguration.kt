package com.ord.testconfig

import com.ord.core.ai_provider.timing.OpenAICallTimingRecorder
import com.ord.testing_utils.timing.CollectingOpenAICallTimingRecorder
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean

/** Adds a recorder next to the production logging one, so CI can report OpenAI latency per test. */
@TestConfiguration
class OpenAICallTimingTestConfiguration {
    @Bean
    fun collectingOpenAICallTimingRecorder(): OpenAICallTimingRecorder = CollectingOpenAICallTimingRecorder()
}
