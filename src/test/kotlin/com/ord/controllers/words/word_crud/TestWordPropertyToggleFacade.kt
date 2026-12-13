package com.ord.controllers.words.word_crud

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.security.UserRepository
import com.ord.core.user.model.UserEntity
import com.ord.core.word.api.crud.requests.dto.WordBulkActionRequest
import com.ord.core.word.api.crud.requests.enums.WordToggleableProperty
import com.ord.core.word.models.word.WordEntity
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.core.word.repositories.WordRepository
import com.ord.features.bank.repository.BankRepository
import com.ord.features.bank.service.BankService
import com.ord.seeders.entities.BankGroupSeeder
import com.ord.seeders.entities.BankSeeder
import com.ord.seeders.entities.WordSeeder
import com.ord.seeders.factories.WordFactory
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@DisplayName("- WordCRUDController - property toggle (WordPropertyToggleFacade)")
class TestWordPropertyToggleFacade @Autowired constructor(
    wordRepository: WordRepository,
    wordProgressRepository: WordProgressRepository,
    bankRepository: BankRepository,
    bankSeeder: BankSeeder,
    bankService: BankService,
    wordSeeder: WordSeeder,
    bankGroupSeeder: BankGroupSeeder,
    wordMockFactory: WordFactory,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    webClient: WebTestClient,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : WordCRUDTestBase(
    wordRepository = wordRepository,
    wordProgressRepository = wordProgressRepository,
    bankRepository = bankRepository,
    bankSeeder = bankSeeder,
    bankService = bankService,
    wordSeeder = wordSeeder,
    bankGroupSeeder = bankGroupSeeder,
    wordMockFactory = wordMockFactory,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    webClient = webClient,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {
    @Nested
    @DisplayName("[POST] /api/v1/words/{id}/toggle-property - toggle word's property")
    inner class TogglePropertyForOneWordTests {
        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @ParameterizedTest
            @EnumSource(WordToggleableProperty::class)
            fun `200 - Word's boolean properties can be toggled from false to true`(property: WordToggleableProperty) {
                val wordEntity: WordEntity = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)

                wordEntity.updateBooleanProperty(property, false)

                val response = wordsAPIClient.togglePropertyForOneWord(
                    id = wordEntity.id!!,
                    property = property,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify word property was toggled in database
                val word = wordRepository.findByIdAndUserId(
                    id = wordEntity.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                word shouldNotBe null
                word!!.assertBooleanProperty(property, true)
            }

            @ParameterizedTest
            @EnumSource(WordToggleableProperty::class)
            fun `200 - Word's boolean properties can be toggled from true to false`(property: WordToggleableProperty) {
                val wordEntity: WordEntity = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)

                wordEntity.updateBooleanProperty(property, true)

                val response = wordsAPIClient.togglePropertyForOneWord(
                    id = wordEntity.id!!,
                    property = property,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify word property was toggled in database
                val word = wordRepository.findByIdAndUserId(
                    id = wordEntity.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                word shouldNotBe null
                word!!.assertBooleanProperty(property, false)
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - Anonymous user cannot toggle word's property`() {
                val wordEntity: WordEntity = wordSeeder.seedOneEntity()

                val response = wordsAPIClient.togglePropertyForOneWord(
                    id = wordEntity.id!!,
                    property = WordToggleableProperty.IS_BOOKMARKED,
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `404 - Word's property cannot be toggled by other user than the one who created it`() {
                val anotherUser: UserEntity = seedOtherUser()
                val wordEntity: WordEntity = wordSeeder.seedOneEntityForUser(anotherUser.id!!)

                val response = wordsAPIClient.togglePropertyForOneWord(
                    id = wordEntity.id!!,
                    property = WordToggleableProperty.IS_BOOKMARKED,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `404 - Word's property cannot be toggled if word does not exist`() {
                val response = wordsAPIClient.togglePropertyForOneWord(
                    id = UUID.randomUUID(),
                    property = WordToggleableProperty.IS_BOOKMARKED,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `400 - Word's property cannot be toggled if property is not provided`() {
                val wordEntity: WordEntity = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)

                val response = wordsAPIClient.togglePropertyForOneWord(
                    id = wordEntity.id!!,
                    property = null,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }
        }
    }

    @Nested
    @DisplayName("[POST] /api/v1/words/toggle-property-for-multiple-words - toggle property for multiple words")
    inner class TogglePropertyForManyWordsTests {
        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @ParameterizedTest
            @EnumSource(WordToggleableProperty::class)
            fun `200 - Words' boolean properties can be toggled from false to true`(property: WordToggleableProperty) {
                val wordEntities: List<WordEntity> = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                )

                wordEntities.forEach {
                    it.updateBooleanProperty(property, false)
                }

                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = property,
                    body = WordBulkActionRequest(ids = wordEntities.map { it.id!! }),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify all words are toggled
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.assertBooleanProperty(property, true)
                }
            }

            @ParameterizedTest
            @EnumSource(WordToggleableProperty::class)
            fun `200 - Words' boolean properties can be toggled from true to false`(property: WordToggleableProperty) {
                val wordEntities: List<WordEntity> = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                )

                wordEntities.forEach {
                    it.updateBooleanProperty(property, true)
                }

                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = property,
                    body = WordBulkActionRequest(ids = wordEntities.map { it.id!! }),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify all words are toggled
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.assertBooleanProperty(property, false)
                }
            }

            @ParameterizedTest
            @EnumSource(WordToggleableProperty::class)
            fun `200 - All words should be toggled even if one word does not exist`(property: WordToggleableProperty) {
                val wordEntities: List<WordEntity> = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                )

                wordEntities.forEach {
                    it.updateBooleanProperty(property, false)
                }

                val nonExistentWordEntity = wordSeeder.seedOneEntity()

                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = property,
                    body = WordBulkActionRequest(ids = wordEntities.map { it.id!! } + nonExistentWordEntity.id!!),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify existing words are toggled
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.assertBooleanProperty(property, true)
                }
            }

            @ParameterizedTest
            @EnumSource(WordToggleableProperty::class)
            fun `200 - Word of another user should not be toggled`(property: WordToggleableProperty) {
                val anotherUser: UserEntity = seedOtherUser()

                val wordEntities: List<WordEntity> = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id
                )

                val wordsFromAnotherUser: List<WordEntity> = wordSeeder.seedMultipleEntitiesForUser(
                    userId = anotherUser.id!!
                )

                (wordEntities + wordsFromAnotherUser).forEach {
                    it.updateBooleanProperty(property, true)
                }

                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = property,
                    body = WordBulkActionRequest(ids = (wordEntities + wordsFromAnotherUser).map { it.id!! }),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // All words from authenticated user should be toggled
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.assertBooleanProperty(property, false)
                }

                // All words from another user should not be toggled
                wordsFromAnotherUser.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = anotherUser.id
                    ).block()
                    word shouldNotBe null
                    word!!.assertBooleanProperty(property, true)
                }
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - Anonymous user cannot toggle words' property`() {
                val wordEntities: List<WordEntity> = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id
                )

                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = WordToggleableProperty.IS_BOOKMARKED,
                    body = WordBulkActionRequest(ids = wordEntities.map { it.id!! }),
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `400 - Bad request when no words' ids are provided`() {
                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = WordToggleableProperty.IS_BOOKMARKED,
                    body = WordBulkActionRequest(ids = emptyList()),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - Cannot change non boolean property for multiple words`() {
                val wordEntities: List<WordEntity> = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                )

                wordEntities.forEach {
                    it.updateBooleanProperty(WordToggleableProperty.IS_BOOKMARKED, false)
                }

                // Test with null property to trigger BAD_REQUEST
                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = null,
                    body = WordBulkActionRequest(ids = wordEntities.map { it.id!! }),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `404 - When all words do not belong to the user`() {
                val anotherUser: UserEntity = seedOtherUser()

                val wordEntities: List<WordEntity> = wordSeeder.seedMultipleEntitiesForUser(
                    userId = anotherUser.id!!
                )

                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = WordToggleableProperty.IS_BOOKMARKED,
                    body = WordBulkActionRequest(ids = wordEntities.map { it.id!! }),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `404 - When all words do not exist`() {
                val nonExistentIds = List(5) { UUID.randomUUID() }

                val response = wordsAPIClient.togglePropertyForManyWords(
                    property = WordToggleableProperty.IS_BOOKMARKED,
                    body = WordBulkActionRequest(ids = nonExistentIds),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }
        }
    }
}
