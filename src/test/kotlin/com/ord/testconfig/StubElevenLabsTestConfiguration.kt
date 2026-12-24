package com.ord.testconfig

import com.ord.core.ai_provider_usage.services.AiProviderUsageService
import com.ord.core.tts.services.ElevenLabsTTSClientService
import com.ord.stubs.ai.StubElevenLabsTTSClientService
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

/**
 * TTS is stubbed in both smoke and live (`INTEGRATION_TESTS=true`) runs, so tests never call ElevenLabs.
 * The bean name matches [com.ord.config.e2e.AiStubBeansConfiguration] so the two overrides collapse into one.
 */
@TestConfiguration
class StubElevenLabsTestConfiguration {

    @Bean
    @Primary
    fun elevenLabsTTSClientService(
        aiProviderUsageService: AiProviderUsageService,
    ): ElevenLabsTTSClientService = StubElevenLabsTTSClientService(aiProviderUsageService)
}
