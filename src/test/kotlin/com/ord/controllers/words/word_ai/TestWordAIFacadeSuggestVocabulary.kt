package com.ord.controllers.words.word_ai

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.security.UserRepository
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.shouldBe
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
@DisplayName("- WordAIController [POST] /api/v1/words/ai/suggest-vocabulary - suggest vocabulary")
class TestWordAIFacadeSuggestVocabulary @Autowired constructor(
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    webClient: WebTestClient,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : WordAITestBase(
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    webClient = webClient,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {

    @Nested
    @DisplayName("Positive")
    inner class Positive {

        @Test
        fun `200 - should generate vocabulary suggestions without context`() {
            val request = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = null,
                excludedWords = null
            )

            val response = wordAIAPIClient.suggestVocabulary(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.suggestions.shouldNotBeEmpty()
            response.suggestions.size shouldBeGreaterThanOrEqualTo 10

            response.suggestions.forEach { suggestion ->
                suggestion.word.shouldNotBeBlank()
                suggestion.translation.shouldNotBeBlank()
                suggestion.definition.shouldNotBeBlank()
            }

            assertAiProviderUsageLogCreated(authenticatedUser.userInfo.id, "WORDS_SUGGEST_VOCABULARY")
        }

        @Test
        fun `200 - should generate vocabulary suggestions with context`() {
            val request = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = "for business meetings and professional emails",
                excludedWords = null
            )

            val response = wordAIAPIClient.suggestVocabulary(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.suggestions.shouldNotBeEmpty()
            response.suggestions.size shouldBeGreaterThanOrEqualTo 10

            assertAiProviderUsageLogCreated(authenticatedUser.userInfo.id, "WORDS_SUGGEST_VOCABULARY")
        }

        @Test
        fun `200 - should exclude specified words from suggestions`() {
            val excludedWords = listOf("hund", "katt", "hus", "bil", "mat")

            val request = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = null,
                excludedWords = excludedWords
            )

            val response = wordAIAPIClient.suggestVocabulary(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.suggestions.shouldNotBeEmpty()

            // Verify none of the excluded words appear in suggestions
            val suggestedWords = response.suggestions.map { it.word.lowercase() }
            excludedWords.forEach { excludedWord ->
                assert(!suggestedWords.contains(excludedWord.lowercase())) {
                    "Excluded word '$excludedWord' should not appear in suggestions"
                }
            }
        }

        @Test
        fun `200 - should handle empty excludedWords list`() {
            val request = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = null,
                excludedWords = emptyList()
            )

            val response = wordAIAPIClient.suggestVocabulary(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.suggestions.shouldNotBeEmpty()
            response.suggestions.size shouldBeGreaterThanOrEqualTo 10
        }

        @Test
        fun `200 - should generate different suggestions with excludedWords across multiple requests`() {
            // First request without exclusions
            val firstRequest = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = "daily conversation",
                excludedWords = null
            )

            val firstResponse = wordAIAPIClient.suggestVocabulary(
                body = firstRequest,
                user = authenticatedUser
            )

            firstResponse.status shouldBe HttpStatus.OK
            firstResponse.suggestions.shouldNotBeEmpty()

            // Collect words from first response to exclude in second request
            val wordsToExclude = firstResponse.suggestions.map { it.word }

            // Second request excluding words from first response
            val secondRequest = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = "daily conversation",
                excludedWords = wordsToExclude
            )

            val secondResponse = wordAIAPIClient.suggestVocabulary(
                body = secondRequest,
                user = authenticatedUser
            )

            secondResponse.status shouldBe HttpStatus.OK
            secondResponse.suggestions.shouldNotBeEmpty()

            // Verify second response doesn't contain any words from first response
            val secondSuggestedWords = secondResponse.suggestions.map { it.word.lowercase() }
            wordsToExclude.forEach { excludedWord ->
                assert(!secondSuggestedWords.contains(excludedWord.lowercase())) {
                    "Word '$excludedWord' from first request should not appear in second response"
                }
            }
        }
    }

    @Nested
    @DisplayName("Negative")
    inner class Negative {

        @Test
        fun `401 - anonymous user cannot get vocabulary suggestions`() {
            val request = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = null,
                excludedWords = null
            )

            val response = wordAIAPIClient.suggestVocabulary(
                body = request,
                user = null
            )

            response.status shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        fun `400 - context exceeding max length should fail`() {
            val request = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = "a".repeat(501),
                excludedWords = null
            )

            val response = wordAIAPIClient.suggestVocabulary(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        fun `400 - excludedWords exceeding max size should fail`() {
            val tooManyWords = (1..1001).map { "word$it" }

            val request = com.ord.core.word.api.ai.requests.dto.SuggestVocabularyRequest(
                language = LanguageName.NORWEGIAN,
                context = null,
                excludedWords = tooManyWords
            )

            val response = wordAIAPIClient.suggestVocabulary(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.BAD_REQUEST
        }
    }
}
