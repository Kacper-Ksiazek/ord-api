package com.ord.controllers.ai_explainer.ai_explainer

import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.ControllerTestBase
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.features.ai_explainer.models.explanation.AIExplanationMapper
import com.ord.features.ai_explainer.repositories.AIExplanationRepository
import com.ord.testing_utils.api.clients.AIExplainerAPIClient
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import org.junit.jupiter.api.BeforeEach
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

/**
 * Shared setup for the AIExplainerController tests, which are split into several classes so that they can run in parallel.
 */
abstract class AIExplainerTestBase(
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    webClient: WebTestClient,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository,
    protected val aiExplanationRepository: AIExplanationRepository,
    protected val aiExplanationMapper: AIExplanationMapper
) : ControllerTestBase(
    webClient = webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {
    protected val aiExplainerAPIClient = AIExplainerAPIClient(webClient)

    protected lateinit var authenticatedUser: MockedAuthenticatedUser

    @BeforeEach
    fun beforeEach() {
        authenticatedUser = mockAuthenticatedUser(
            languages = mapOf(
                LanguageName.NORWEGIAN to LanguageProficiencyLevel.B2,
                LanguageName.ENGLISH to LanguageProficiencyLevel.C2
            )
        )
    }
}
