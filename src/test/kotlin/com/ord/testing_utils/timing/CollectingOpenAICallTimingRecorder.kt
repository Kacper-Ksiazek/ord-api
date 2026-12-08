package com.ord.testing_utils.timing

import com.ord.core.ai_provider.timing.OpenAICallTiming
import com.ord.core.ai_provider.timing.OpenAICallTimingRecorder

/**
 * Hands every OpenAI call timing to [TestClassTimingListener], which attributes it to the
 * running test and writes `openai-call-timings.csv`. Only real (integration) calls reach it;
 * the AI stubs used by smoke tests never call recorders.
 */
class CollectingOpenAICallTimingRecorder : OpenAICallTimingRecorder {
    override fun record(timing: OpenAICallTiming) = TestClassTimingListener.recordOpenAICall(timing)
}
