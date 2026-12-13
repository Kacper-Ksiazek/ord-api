package com.ord.controllers.words.word_crud

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.security.UserRepository
import com.ord.core.word.api.crud.requests.dto.ChangeBankForMultipleWordsRequest
import com.ord.core.word.api.crud.requests.dto.ChangeBankForSingleWordRequest
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.core.word.repositories.WordRepository
import com.ord.features.bank.api.requests.dto.CreateBankRequest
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
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@DisplayName("- WordCRUDController - bank management (WordBankManagementFacade)")
class TestWordBankManagementFacade @Autowired constructor(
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
    @DisplayName("[POST] /api/v1/words/{id}/change-bank - change word's bank")
    inner class ChangeSingleWordBankTests {
        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - Word's bank can be changed`() {
                val firstBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val secondBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val wordEntity = wordSeeder.seedOneEntityForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = firstBank.id
                )

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id!!,
                    body = ChangeBankForSingleWordRequest(bankId = secondBank.id),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                // Verify word's bank was changed in database
                val updatedWord = wordRepository.findByIdAndUserId(
                    id = wordEntity.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                updatedWord shouldNotBe null
                updatedWord!!.bankId shouldBe secondBank.id
            }

            @Test
            fun `200 - Word's bank can be changed to newly created bank`() {
                val newBankName = "NEW_EXTRA_BANK_NAME"
                val initialBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val wordEntity = wordSeeder.seedOneEntityForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = initialBank.id
                )
                initialBank.name shouldNotBe newBankName

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id!!,
                    body = ChangeBankForSingleWordRequest(
                        bankToCreate = CreateBankRequest(
                            name = newBankName,
                            description = "x".repeat(64)
                        )
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                // Verify word's bank was changed to new bank in database
                val updatedWord = wordRepository.findByIdAndUserId(
                    id = wordEntity.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                updatedWord shouldNotBe null
                updatedWord!!.bankId shouldNotBe initialBank.id
                updatedWord.bankId shouldNotBe null
                // Verify new bank was created with correct name
                val newBank = bankRepository.findByIdAndUserId(
                    id = updatedWord.bankId!!,
                    userId = authenticatedUser.userInfo.id
                ).block()
                newBank shouldNotBe null
                newBank!!.name shouldBe newBankName
            }

            @Test
            fun `200 - Word's bank can be change from null to already existing bank`() {
                val wordEntity = wordSeeder.seedOneEntityForUser(
                    userId = authenticatedUser.userInfo.id
                )
                val newBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                // Verify word initially has no bank
                val wordBeforeChange = wordRepository.findByIdAndUserId(
                    id = wordEntity.id!!,
                    userId = authenticatedUser.userInfo.id
                ).block()
                wordBeforeChange shouldNotBe null
                wordBeforeChange!!.bankId shouldBe null

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id,
                    body = ChangeBankForSingleWordRequest(bankId = newBank.id),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                // Verify word's bank was set
                val updatedWord = wordRepository.findByIdAndUserId(
                    id = wordEntity.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                updatedWord shouldNotBe null
                updatedWord!!.bankId shouldBe newBank.id
            }

            @Test
            fun `200 - Word's bank can be change from null to newly created bank`() {
                val newBankName = "NEW_EXTRA_BANK_NAME"
                val wordEntity = wordSeeder.seedOneEntityForUser(
                    userId = authenticatedUser.userInfo.id
                )

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id!!,
                    body = ChangeBankForSingleWordRequest(
                        bankToCreate = CreateBankRequest(
                            name = newBankName,
                            description = "x".repeat(64)
                        )
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                // Verify word's bank was set to new bank
                val updatedWord = wordRepository.findByIdAndUserId(
                    id = wordEntity.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                updatedWord shouldNotBe null
                updatedWord!!.bankId shouldNotBe null
                // Verify new bank was created with correct name
                val newBank = bankRepository.findByIdAndUserId(
                    id = updatedWord.bankId!!,
                    userId = authenticatedUser.userInfo.id
                ).block()
                newBank shouldNotBe null
                newBank!!.name shouldBe newBankName
            }

            @Test
            fun `200 - Word's bank can be unassigned`() {
                val initialBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val wordEntity = wordSeeder.seedOneEntityForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = initialBank.id
                )
                // Verify word initially has a bank
                val wordBeforeChange = wordRepository.findByIdAndUserId(
                    id = wordEntity.id!!,
                    userId = authenticatedUser.userInfo.id
                ).block()
                wordBeforeChange shouldNotBe null
                wordBeforeChange!!.bankId shouldBe initialBank.id

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id,
                    body = ChangeBankForSingleWordRequest(),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                // Verify word's bank was unassigned
                val updatedWord = wordRepository.findByIdAndUserId(
                    id = wordEntity.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                updatedWord shouldNotBe null
                updatedWord!!.bankId shouldBe null
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - Anonymous user cannot change word's bank`() {
                val wordEntity = wordSeeder.seedOneEntity()

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id!!,
                    body = ChangeBankForSingleWordRequest(),
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `404 - Word's bank cannot be changed by other user than the one who created it`() {
                val anotherUser = seedOtherUser()
                val wordEntity = wordSeeder.seedOneEntityForUser(anotherUser.id!!)

                val bankOfAnotherUser = bankSeeder.seedOneEntityForUser(anotherUser)

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id!!,
                    body = ChangeBankForSingleWordRequest(
                        bankId = bankOfAnotherUser.id
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `404 - Word's bank cannot be changed if word does not exist`() {
                val response = wordsAPIClient.changeWordBank(
                    id = UUID.randomUUID(),
                    body = ChangeBankForSingleWordRequest(),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `404 - Word's bank cannot be changed if bank does not exist`() {
                val wordEntity = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id!!,
                    body = ChangeBankForSingleWordRequest(bankId = UUID.randomUUID()),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `404 - Word's bank cannot be changed if bank does not belong to the user`() {
                val anotherUser = seedOtherUser()
                val wordEntity = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val bank = bankSeeder.seedOneEntityForUser(anotherUser)

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id!!,
                    body = ChangeBankForSingleWordRequest(bankId = bank.id),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `400 - Word's bank cannot be changed if both bankId and bankToCreate are specified`() {
                val wordEntity = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val response = wordsAPIClient.changeWordBank(
                    id = wordEntity.id!!,
                    body = ChangeBankForSingleWordRequest(
                        bankId = bank.id,
                        bankToCreate = CreateBankRequest(
                            name = "Test Bank",
                            description = "Test Description"
                        )
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }
        }
    }

    @Nested
    @DisplayName("[POST] /api/v1/words/change-bank-for-multiple-words - change bank for multiple words")
    inner class ChangeBankForManyWordsAtTheSameTime {
        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - Words' bank can be changed from null to an existing bank`() {
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    amount = 5
                )

                // Verify words initially have no bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe null
                }

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankId = bank.id,
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify all words now have the correct bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe bank.id
                }
            }

            @Test
            fun `200 - Words' bank can be changed from null to a newly created bank`() {
                val bankName = "NEW_EXTRA_BANK_NAME"

                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    amount = 5
                )

                // Verify words initially have no bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe null
                }

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankToCreate = CreateBankRequest(
                            name = bankName,
                            description = "x".repeat(64)
                        ),
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify all words now have the correct bank and the bank was created
                var createdBankId: UUID? = null
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldNotBe null

                    if (createdBankId == null) {
                        createdBankId = word.bankId
                        val createdBank = bankRepository.findByIdAndUserId(
                            id = word.bankId!!,
                            userId = authenticatedUser.userInfo.id
                        ).block()
                        createdBank shouldNotBe null
                        createdBank!!.name shouldBe bankName
                    } else {
                        word.bankId shouldBe createdBankId
                    }
                }
            }

            @Test
            fun `200 - Words' bank can be changed from an existing bank to another existing bank`() {
                val firstBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val secondBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = firstBank.id,
                    amount = 5
                )

                // Verify words initially have the first bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe firstBank.id
                }

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankId = secondBank.id,
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify all words now have the second bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe secondBank.id
                }
            }

            @Test
            fun `200 - Words' bank can be changed from an existing bank to a newly created bank`() {
                val newBankName = "NEW_EXTRA_BANK_NAME"
                val firstBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = firstBank.id,
                    amount = 5
                )

                // Verify words initially have the first bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe firstBank.id
                }

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankToCreate = CreateBankRequest(
                            name = newBankName,
                            description = "x".repeat(64)
                        ),
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify all words now have the new bank and the bank was created
                var createdBankId: UUID? = null
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldNotBe null
                    word.bankId shouldNotBe firstBank.id

                    if (createdBankId == null) {
                        createdBankId = word.bankId
                        val createdBank = bankRepository.findByIdAndUserId(
                            id = word.bankId!!,
                            userId = authenticatedUser.userInfo.id
                        ).block()
                        createdBank shouldNotBe null
                        createdBank!!.name shouldBe newBankName
                    } else {
                        word.bankId shouldBe createdBankId
                    }
                }
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - Anonymous user cannot change words' bank`() {
                val anotherUser = seedOtherUser()
                val initialBank = bankSeeder.seedOneEntityForUser(anotherUser)
                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = anotherUser.id!!,
                    bankId = initialBank.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED

                // Verify words still have the original bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = anotherUser.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe initialBank.id
                }
            }

            @Test
            fun `404 - Words' bank cannot be changed by other user than the one who created them`() {
                val anotherUser = seedOtherUser()
                val initialBank = bankSeeder.seedOneEntityForUser(anotherUser)
                val bankToChange = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = anotherUser.id!!,
                    bankId = initialBank.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankId = bankToChange.id,
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND

                // Verify words still have the original bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = anotherUser.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe initialBank.id
                }
            }

            @Test
            fun `404 - Words' bank cannot be changed if bank does not exist`() {
                val initialBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = initialBank.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankId = UUID.randomUUID(),
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND

                // Verify words still have the original bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe initialBank.id
                }
            }

            @Test
            fun `404 - Words' bank cannot be changed if bank does not belong to the user`() {
                val anotherUser = seedOtherUser()
                val initialBank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val bankOfAnotherUser = bankSeeder.seedOneEntityForUser(anotherUser)

                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = initialBank.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankId = bankOfAnotherUser.id,
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND

                // Verify words still have the original bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe initialBank.id
                }
            }

            @Test
            fun `400 - Words' bank cannot be changed if both bankId and bankToCreate are specified`() {
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankId = bank.id,
                        bankToCreate = CreateBankRequest(
                            name = "Test Bank",
                            description = "Test Description"
                        ),
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST

                // Verify words still have no bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe null
                }
            }

            @Test
            fun `400 - Words' bank cannot be changed if bankToCreate name is empty`() {
                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankToCreate = CreateBankRequest(
                            name = "",
                            description = "Test Description"
                        ),
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST

                // Verify words still have no bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe null
                }
            }

            @Test
            fun `400 - Words' bank cannot be changed if bankToCreate name is identical to already existing bank name`() {
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankToCreate = CreateBankRequest(
                            name = bank.name,
                            description = "Test Description"
                        ),
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST

                // Verify words still have no bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe null
                }
            }

            @Test
            fun `400 - Words' bank cannot be changed if bankToCreate description is longer than 255 characters`() {
                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankToCreate = CreateBankRequest(
                            name = "Test Bank",
                            description = "x".repeat(256)
                        ),
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST

                // Verify words still have no bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe null
                }
            }

            @Test
            fun `400 - Words' bank cannot be changed if bankToCreate description is empty`() {
                val wordEntities = wordSeeder.seedMultipleEntitiesForUser(
                    userId = authenticatedUser.userInfo.id,
                    amount = 3
                )

                val response = wordsAPIClient.changeBankForMultipleWords(
                    body = ChangeBankForMultipleWordsRequest(
                        bankToCreate = CreateBankRequest(
                            name = "Test Bank",
                            description = ""
                        ),
                        wordIds = wordEntities.map { it.id!! }
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST

                // Verify words still have no bank
                wordEntities.forEach { wordEntity ->
                    val word = wordRepository.findByIdAndUserId(
                        id = wordEntity.id!!,
                        userId = authenticatedUser.userInfo.id
                    ).block()
                    word shouldNotBe null
                    word!!.bankId shouldBe null
                }
            }
        }
    }
}
