package com.ord.controllers.ai_explainer.ai_explainer

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.models.AiProviderUsageOperationType
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.security.UserRepository
import com.ord.features.ai_explainer.api.requests.ExplainPhraseAutocompleteRequest
import com.ord.features.ai_explainer.api.requests.ExplainPhraseEnhanceRequest
import com.ord.features.ai_explainer.api.requests.ExplainPhraseFollowUpRequest
import com.ord.features.ai_explainer.model.enums.ExplainPhraseFollowUpAction
import com.ord.features.ai_explainer.models.explanation.AIExplanationMapper
import com.ord.features.ai_explainer.repositories.AIExplanationRepository
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotBeBlank
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
@DisplayName("- AIExplainerController")
class TestAIExplainerFacade @Autowired constructor(
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    webClient: WebTestClient,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository,
    aiExplanationRepository: AIExplanationRepository,
    aiExplanationMapper: AIExplanationMapper
) : AIExplainerTestBase(
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    webClient = webClient,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository,
    aiExplanationRepository = aiExplanationRepository,
    aiExplanationMapper = aiExplanationMapper
) {
    @Nested
    @DisplayName("[POST] /api/v1/ai-explainer/explain-phrase/follow-up - follow up on explanation")
    inner class FollowUpExplainPhrase {

        private val samplePreviousExplanation =
            "The word \"hund\" means \"dog\" in Norwegian. It is a common noun used for pets and animals."

        @Nested
        @DisplayName("Positive")
        inner class Positive {

            @Test
            fun `200 - should generate simpler follow-up`() {
                val request = ExplainPhraseFollowUpRequest(
                    phrase = "hund",
                    language = LanguageName.NORWEGIAN,
                    previousExplanation = samplePreviousExplanation,
                    action = ExplainPhraseFollowUpAction.SIMPLER,
                )

                val response = aiExplainerAPIClient.followUpExplainPhrase(
                    body = request,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.OK
                response.explanation.shouldNotBeBlank()
                assertAiProviderUsageLogCreated(
                    authenticatedUser.userInfo.id,
                    AiProviderUsageOperationType.AIExplainer.FollowUp.SIMPLER,
                )
            }

            @Test
            fun `200 - should generate more examples follow-up`() {
                val request = ExplainPhraseFollowUpRequest(
                    phrase = "hund",
                    language = LanguageName.NORWEGIAN,
                    previousExplanation = samplePreviousExplanation,
                    action = ExplainPhraseFollowUpAction.MORE_EXAMPLES,
                )

                val response = aiExplainerAPIClient.followUpExplainPhrase(
                    body = request,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.OK
                response.explanation.shouldNotBeBlank()
                assertAiProviderUsageLogCreated(
                    authenticatedUser.userInfo.id,
                    AiProviderUsageOperationType.AIExplainer.FollowUp.MORE_EXAMPLES,
                )
            }

            @Test
            fun `200 - should generate similar expressions follow-up`() {
                val request = ExplainPhraseFollowUpRequest(
                    phrase = "hund",
                    language = LanguageName.NORWEGIAN,
                    previousExplanation = samplePreviousExplanation,
                    action = ExplainPhraseFollowUpAction.SIMILAR_EXPRESSIONS,
                )

                val response = aiExplainerAPIClient.followUpExplainPhrase(
                    body = request,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.OK
                response.explanation.shouldNotBeBlank()
                assertAiProviderUsageLogCreated(
                    authenticatedUser.userInfo.id,
                    AiProviderUsageOperationType.AIExplainer.FollowUp.SIMILAR_EXPRESSIONS,
                )
            }

        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {

            @Test
            fun `401 - anonymous user cannot get follow-up`() {
                val request = ExplainPhraseFollowUpRequest(
                    phrase = "hund",
                    language = LanguageName.NORWEGIAN,
                    previousExplanation = samplePreviousExplanation,
                    action = ExplainPhraseFollowUpAction.SIMPLER,
                )

                val response = aiExplainerAPIClient.followUpExplainPhrase(
                    body = request,
                    user = null,
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `400 - empty previous explanation should fail`() {
                val request = ExplainPhraseFollowUpRequest(
                    phrase = "hund",
                    language = LanguageName.NORWEGIAN,
                    previousExplanation = "",
                    action = ExplainPhraseFollowUpAction.SIMPLER,
                )

                val response = aiExplainerAPIClient.followUpExplainPhrase(
                    body = request,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - previous explanation exceeding max length should fail`() {
                val request = ExplainPhraseFollowUpRequest(
                    phrase = "hund",
                    language = LanguageName.NORWEGIAN,
                    previousExplanation = "a".repeat(4001),
                    action = ExplainPhraseFollowUpAction.SIMPLER,
                )

                val response = aiExplainerAPIClient.followUpExplainPhrase(
                    body = request,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - user without proficiency in language should fail`() {
                val request = ExplainPhraseFollowUpRequest(
                    phrase = "hola",
                    language = LanguageName.SPANISH,
                    previousExplanation = samplePreviousExplanation,
                    action = ExplainPhraseFollowUpAction.SIMPLER,
                )

                val response = aiExplainerAPIClient.followUpExplainPhrase(
                    body = request,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - context exceeding max length should fail`() {
                val request = ExplainPhraseFollowUpRequest(
                    phrase = "hund",
                    language = LanguageName.NORWEGIAN,
                    previousExplanation = samplePreviousExplanation,
                    action = ExplainPhraseFollowUpAction.SIMPLER,
                    context = "a".repeat(2001),
                )

                val response = aiExplainerAPIClient.followUpExplainPhrase(
                    body = request,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }
        }
    }

    @Nested
    @DisplayName("[POST] /api/v1/ai-explainer/autocomplete - tab completion for the explain input")
    inner class AutocompletePhrase {

        @Nested
        @DisplayName("Positive")
        inner class Positive {

            @Test
            fun `200 - should return a completion without logging AI usage`() {
                val request = ExplainPhraseAutocompleteRequest(
                    prefix = "break the",
                    language = LanguageName.ENGLISH,
                )

                val response = aiExplainerAPIClient.autocompletePhrase(
                    body = request,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null
                response.body!!.completion.shouldNotBeBlank()
                assertAiProviderUsageLogNotCreated(
                    authenticatedUser.userInfo.id,
                    AiProviderUsageOperationType.AIExplainer.AUTOCOMPLETE,
                )
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {

            @Test
            fun `401 - anonymous user cannot get a completion`() {
                val response = aiExplainerAPIClient.autocompletePhrase(
                    body = ExplainPhraseAutocompleteRequest(prefix = "break the", language = LanguageName.ENGLISH),
                    user = null,
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `400 - blank prefix should fail`() {
                val response = aiExplainerAPIClient.autocompletePhrase(
                    body = ExplainPhraseAutocompleteRequest(prefix = "  ", language = LanguageName.ENGLISH),
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - prefix exceeding max length should fail`() {
                val response = aiExplainerAPIClient.autocompletePhrase(
                    body = ExplainPhraseAutocompleteRequest(prefix = "a".repeat(256), language = LanguageName.ENGLISH),
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - user without proficiency in language should fail`() {
                val response = aiExplainerAPIClient.autocompletePhrase(
                    body = ExplainPhraseAutocompleteRequest(prefix = "hol", language = LanguageName.SPANISH),
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }
        }
    }

    @Nested
    @DisplayName("[POST] /api/v1/ai-explainer/explain-phrase/enhance - rewrite the typed request")
    inner class EnhancePrompt {

        @Test
        fun `200 - should return a non-blank enhanced request within the length limit`() {
            val response = aiExplainerAPIClient.enhancePrompt(
                body = ExplainPhraseEnhanceRequest(prompt = "tell me more about a word contraction", language = LanguageName.ENGLISH),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body!!.prompt.shouldNotBeBlank()
            response.body!!.prompt.length shouldBeLessThanOrEqual 255

            assertAiProviderUsageLogCreated(authenticatedUser.userInfo.id, "AI_EXPLAINER_ENHANCE_PROMPT")
        }

        @Test
        fun `400 - blank prompt should fail`() {
            aiExplainerAPIClient.enhancePrompt(
                body = ExplainPhraseEnhanceRequest(prompt = "  ", language = LanguageName.ENGLISH),
                user = authenticatedUser
            ).status shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        fun `400 - prompt exceeding max length should fail`() {
            aiExplainerAPIClient.enhancePrompt(
                body = ExplainPhraseEnhanceRequest(prompt = "a".repeat(256), language = LanguageName.ENGLISH),
                user = authenticatedUser
            ).status shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        fun `400 - user without proficiency in language should fail`() {
            aiExplainerAPIClient.enhancePrompt(
                body = ExplainPhraseEnhanceRequest(prompt = "hola", language = LanguageName.SPANISH),
                user = authenticatedUser
            ).status shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        fun `401 - enhance without authentication should fail`() {
            aiExplainerAPIClient.enhancePrompt(
                body = ExplainPhraseEnhanceRequest(prompt = "hund", language = LanguageName.NORWEGIAN)
            ).status shouldBe HttpStatus.UNAUTHORIZED
        }
    }
}
