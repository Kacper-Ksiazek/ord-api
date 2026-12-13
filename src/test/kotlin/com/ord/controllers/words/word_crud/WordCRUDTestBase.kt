package com.ord.controllers.words.word_crud

import io.kotest.matchers.shouldBe
import com.ord.core.word.api.crud.requests.enums.WordToggleableProperty
import com.ord.core.word.models.word.WordEntity
import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.ControllerTestBase
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.security.UserRepository
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.core.word.repositories.WordRepository
import com.ord.features.bank.repository.BankRepository
import com.ord.features.bank.service.BankService
import com.ord.seeders.entities.BankGroupSeeder
import com.ord.seeders.entities.BankSeeder
import com.ord.seeders.entities.WordSeeder
import com.ord.seeders.factories.WordFactory
import com.ord.testing_utils.api.clients.WordDetailsAPIClient
import com.ord.testing_utils.api.clients.WordsAPIClient
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import java.util.*
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

/**
 * Shared setup for the WordCRUDController tests, which are split into several classes so that they can run in parallel.
 */
abstract class WordCRUDTestBase(
    protected val wordRepository: WordRepository,
    protected val wordProgressRepository: WordProgressRepository,
    protected val bankRepository: BankRepository,
    protected val bankSeeder: BankSeeder,
    protected val bankService: BankService,
    protected val wordSeeder: WordSeeder,
    protected val bankGroupSeeder: BankGroupSeeder,
    protected val wordMockFactory: WordFactory,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    webClient: WebTestClient,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : ControllerTestBase(
    webClient = webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {
    protected val wordsAPIClient = WordsAPIClient(webClient)
    protected val wordDetailsAPIClient = WordDetailsAPIClient(webClient)

    protected lateinit var authenticatedUser: MockedAuthenticatedUser

    @BeforeEach
    fun beforeEach() {
        authenticatedUser = mockAuthenticatedUser()
    }

    @AfterEach
    fun afterEach() {
        userRepository.deleteById(authenticatedUser.userInfo.id).block()
    }

    // Register a utility function to assert the boolean property of a word
    protected fun WordEntity.assertBooleanProperty(property: WordToggleableProperty, expectedValue: Boolean) {
        when (property) {
            WordToggleableProperty.IS_BOOKMARKED -> isBookmarked shouldBe expectedValue
        }
    }

    // Register a utility function to update the boolean property of a word and also assert its new value
    protected fun WordEntity.updateBooleanProperty(property: WordToggleableProperty, value: Boolean) {
        when (property) {
            WordToggleableProperty.IS_BOOKMARKED -> isBookmarked = value
        }

        wordRepository.save(this).block()

        this.assertBooleanProperty(property, value)
    }
}
