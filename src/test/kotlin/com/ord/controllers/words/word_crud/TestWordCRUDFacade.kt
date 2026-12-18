package com.ord.controllers.words.word_crud

import com.ord.config.GamesConfig
import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.security.UserRepository
import com.ord.core.word.api.crud.requests.dto.CreateWordRequest
import com.ord.core.word.api.crud.requests.dto.LookupDefinedWordsRequest
import com.ord.core.word.api.crud.requests.dto.UnsafeGetManyWordsRequest
import com.ord.core.word.api.crud.requests.dto.UpdateWordRequest
import com.ord.core.word.api.crud.requests.enums.GetAllWordsSortOptions
import com.ord.core.word.api.crud.requests.enums.WordToggleableProperty
import com.ord.core.word.api.crud.responses.dto.SingleWordResponse
import com.ord.core.word.api.crud.responses.dto.WordListItem
import com.ord.core.word.api.details.requests.dto.CreateWordDetailsRequest
import com.ord.core.word.models.word.WordDTO
import com.ord.core.word.models.word.WordEntity
import com.ord.core.word.models.word.enums.WordExtraMark
import com.ord.core.word.models.word.enums.WordType
import com.ord.core.word.models.word_details.enums.WordCollocationFrequency
import com.ord.core.word.models.word_progress.WordProgressEntity
import com.ord.core.word.models.word_details.jsonb.ExampleSentence
import com.ord.core.word.models.word_details.jsonb.WordCollocation
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.core.word.repositories.WordRepository
import com.ord.features.bank.api.requests.dto.CreateBankRequest
import com.ord.features.bank.repository.BankRepository
import com.ord.features.bank.service.BankService
import com.ord.seeders.entities.BankGroupSeeder
import com.ord.seeders.entities.BankSeeder
import com.ord.seeders.entities.WordSeeder
import com.ord.seeders.factories.WordFactory
import com.ord.shared.api.dto.responses.PaginatedDataResponse
import com.ord.shared.domain.enums.SortDirection
import com.ord.testing_utils.api.dto.APIClientResponse
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@DisplayName("- WordCRUDController")
class TestWordCRUDFacade @Autowired constructor(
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
    @DisplayName("[GET] /api/v1/words/ - get many words")
    inner class GetManyWords {
        val learningLanguage: LanguageName = LanguageName.NORWEGIAN

        @BeforeEach
        fun seedDatabaseWithWords() {
            wordSeeder.seedMultipleEntitiesForUser(
                userId = authenticatedUser.userInfo.id,
                amount = 100,
                language = learningLanguage
            )
        }

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            private fun makeManyWordsRequest(
                page: Int? = null,
                perPage: Int? = null,

                wordType: WordType? = null,
                wordTypes: List<WordType>? = null,
                mastered: Boolean? = null,
                due: Boolean? = null,
                searchingPhrase: String? = null,
                bookmarked: Boolean? = null,
                wordExtraMark: WordExtraMark? = null,
                wordExtraMarks: List<WordExtraMark>? = null,

                banksIds: Set<UUID>? = null,
                banksGroupsIds: Set<UUID>? = null,

                sortDirection: SortDirection? = null,
                sortBy: GetAllWordsSortOptions? = null,
            ): PaginatedDataResponse<WordListItem> {
                val request = UnsafeGetManyWordsRequest(
                    language = learningLanguage,
                    page = page,
                    perPage = perPage,
                    wordType = wordType,
                    wordTypes = wordTypes,
                    mastered = mastered,
                    due = due,
                    searchingPhrase = searchingPhrase,
                    bookmarked = bookmarked,
                    wordExtraMark = wordExtraMark,
                    wordExtraMarks = wordExtraMarks,
                    banksIds = banksIds?.toList(),
                    bankGroupsIds = banksGroupsIds?.toList(),
                    sortDirection = sortDirection,
                    sortBy = sortBy
                )

                val response = wordsAPIClient.searchWords(
                    body = request,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null

                return response.body!!
            }


            @Test
            fun `200 - Words can be fetched`() {
                makeManyWordsRequest()
            }

            @Test
            fun `200 - All words should belong to the user who requested them`() {
                // Generate a few random words for different user
                val anotherUser = seedOtherUser()

                wordSeeder.seedMultipleEntitiesForUser(
                    userId = anotherUser.id!!,
                    amount = 10,
                    language = learningLanguage
                )

                val expectedAmountOfAllWords =
                    wordRepository.findAllByUserId(authenticatedUser.userInfo.id).collectList().block()!!.size
                val actualAmountOfWords = makeManyWordsRequest(perPage = 500).data.size

                actualAmountOfWords shouldBe expectedAmountOfAllWords
            }

            @Test
            fun `200 - Words can be fetched with pagination`() {
                val pageOne = makeManyWordsRequest(page = 0, perPage = 10)
                val pageSix = makeManyWordsRequest(page = 5, perPage = 10)

                pageOne.pagination.totalPages shouldBe 10

                pageOne.data.size shouldBe 10
                pageOne.pagination.page shouldBe 0

                pageSix.data.size shouldBe 10
                pageSix.pagination.page shouldBe 5

                pageOne.data.forEach { wordFromPageOne ->
                    pageSix.data.find { it.id == wordFromPageOne.id } shouldBe null
                }
            }

            @Test
            fun `200 - Words can be fetched with sorting - DESC`() {
                val descSorted =
                    makeManyWordsRequest(sortBy = GetAllWordsSortOptions.SOURCE_WORD, sortDirection = SortDirection.DESC)

                descSorted.data.map { it.sourceWord }.zipWithNext { previous, current ->
                    // Check if the previous value is greater than the current one
                    current.compareTo(previous) shouldBeLessThan 0
                }
            }

            @Test
            fun `200 - Words can be fetched with sorting - ASC`() {
                val descSorted =
                    makeManyWordsRequest(sortBy = GetAllWordsSortOptions.SOURCE_WORD, sortDirection = SortDirection.ASC)

                descSorted.data.map { it.sourceWord }.zipWithNext { previous, current ->
                    // Check if the previous value is greater than the current one
                    previous.compareTo(current) shouldBeLessThan 0
                }
            }

            @Test
            fun `200 - Words can be fetched with filtering - by word type`() {
                val body = makeManyWordsRequest(
                    wordType = WordType.IDIOM,
                    perPage = 500
                )

                body.data.forEach {
                    it.type shouldBe WordType.IDIOM
                }
            }

            @Test
            fun `200 - Words can be fetched with filtering - by searching phrase`() {
                val expectedWordMark = "EXPECTED_WORD_MARK"

                wordRepository.save(
                    wordMockFactory.mockEntity(
                        userId = authenticatedUser.userInfo.id,
                        sourceWord = "kacper1",
                        translation = expectedWordMark,
                        language = learningLanguage
                    )
                ).block()

                wordRepository.save(
                    wordMockFactory.mockEntity(
                        userId = authenticatedUser.userInfo.id,
                        sourceWord = "KACPER2",
                        translation = expectedWordMark,
                        language = learningLanguage
                    )
                ).block()

                wordRepository.save(
                    wordMockFactory.mockEntity(
                        userId = authenticatedUser.userInfo.id,
                        sourceWord = "per3",
                        translation = expectedWordMark,
                        language = learningLanguage
                    )
                ).block()

                wordRepository.save(
                    wordMockFactory.mockEntity(
                        userId = authenticatedUser.userInfo.id,
                        sourceWord = expectedWordMark + "1",
                        translation = "kacper",
                        language = learningLanguage
                    )
                ).block()

                wordRepository.save(
                    wordMockFactory.mockEntity(
                        userId = authenticatedUser.userInfo.id,
                        sourceWord = expectedWordMark + "2",
                        translation = "KACPER",
                        language = learningLanguage
                    )
                ).block()

                wordRepository.save(
                    wordMockFactory.mockEntity(
                        userId = authenticatedUser.userInfo.id,
                        sourceWord = expectedWordMark + "3",
                        translation = "PER",
                        language = learningLanguage
                    )
                ).block()

                val body = makeManyWordsRequest(
                    searchingPhrase = "kacper",
                    perPage = 500
                )

                body.data.forEach { t ->
                    assert(t.sourceWord.contains(expectedWordMark) || t.translation.contains(expectedWordMark))
                }
            }

            @Test
            fun `200 - Words can be fetched with filtering - by extra mark`() {
                val body = makeManyWordsRequest(
                    wordExtraMark = WordExtraMark.OFFENSIVE,
                    perPage = 500
                )

                body.data.forEach {
                    it.extraMark shouldBe WordExtraMark.OFFENSIVE
                }
            }

            @ParameterizedTest
            @ValueSource(booleans = [true, false])
            fun `200 - Words can be fetched with filtering - by bookmarked `(bookmarked: Boolean) {
                val wordsToAdd = List(10) {
                    wordMockFactory
                        .mockEntity(
                            userId = authenticatedUser.userInfo.id,
                        ).apply { isBookmarked = bookmarked }
                }

                wordRepository.saveAll(wordsToAdd).collectList().block()

                val body = makeManyWordsRequest(
                    bookmarked = bookmarked,
                    perPage = 500
                )

                body.data.forEach {
                    it.isBookmarked shouldBe bookmarked
                }
            }

            @ParameterizedTest
            @ValueSource(booleans = [true, false])
            fun `200 - Words can be fetched with filtering - by mastered status `(mastered: Boolean) {
                seedWordsWithProgress { wordId, index ->
                    WordProgressEntity(
                        wordId = wordId,
                        userId = authenticatedUser.userInfo.id,
                        masteryLevel = if (index % 2 == 0) GamesConfig.WordMastery.MAX_LEVEL else 1,
                    )
                }

                val body: PaginatedDataResponse<WordListItem> = makeManyWordsRequest(
                    mastered = mastered,
                    perPage = 500
                )

                body.data.isNotEmpty() shouldBe true
                body.data.forEach {
                    it.progress?.isMastered shouldBe mastered
                }
            }

            @ParameterizedTest
            @ValueSource(booleans = [true, false])
            fun `200 - Words can be fetched with filtering - by due status `(due: Boolean) {
                seedWordsWithProgress { wordId, index ->
                    WordProgressEntity(
                        wordId = wordId,
                        userId = authenticatedUser.userInfo.id,
                        masteryLevel = 2,
                        nextReviewAt = Instant.now().plus(if (index % 2 == 0) -1L else 3L, ChronoUnit.DAYS),
                    )
                }

                val body: PaginatedDataResponse<WordListItem> = makeManyWordsRequest(
                    due = due,
                    perPage = 500
                )

                body.data.isNotEmpty() shouldBe true
                body.data.forEach {
                    it.progress?.isDue shouldBe due
                }
            }

            @Test
            fun `200 - Mastered words are never due, even when their review date has passed`() {
                seedWordsWithProgress { wordId, _ ->
                    WordProgressEntity(
                        wordId = wordId,
                        userId = authenticatedUser.userInfo.id,
                        masteryLevel = 5,
                        masteredAt = Instant.now().minus(40L, ChronoUnit.DAYS),
                        nextReviewAt = Instant.now().minus(1L, ChronoUnit.DAYS),
                    )
                }

                makeManyWordsRequest(due = true, perPage = 500).data.forEach {
                    it.progress?.masteryLevel shouldNotBe 5
                }

                val notDue = makeManyWordsRequest(due = false, perPage = 500).data.filter { it.progress?.masteryLevel == 5 }
                notDue.isNotEmpty() shouldBe true
                notDue.forEach { it.progress?.isDue shouldBe false }
            }

            @Test
            fun `200 - Words can be sorted by the next review date`() {
                seedWordsWithProgress { wordId, index ->
                    WordProgressEntity(
                        wordId = wordId,
                        userId = authenticatedUser.userInfo.id,
                        masteryLevel = 2,
                        nextReviewAt = Instant.now().plus(index.toLong(), ChronoUnit.DAYS),
                    )
                }

                val body = makeManyWordsRequest(
                    sortBy = GetAllWordsSortOptions.NEXT_REVIEW_AT,
                    sortDirection = SortDirection.ASC,
                    perPage = 500
                )

                val reviewDates = body.data.map { it.progress!!.nextReviewAt }
                reviewDates shouldBe reviewDates.sorted()
            }

            private fun seedWordsWithProgress(progressFor: (wordId: UUID, index: Int) -> WordProgressEntity) {
                val wordsToAdd = wordRepository.saveAll(
                    List(10) {
                        wordMockFactory.mockEntity(
                            userId = authenticatedUser.userInfo.id,
                            language = learningLanguage,
                        )
                    },
                ).collectList().block()!!

                wordProgressRepository.saveAll(
                    wordsToAdd.mapIndexed { index, word -> progressFor(word.id!!, index) },
                ).collectList().block()
            }

            @Test
            fun `200 - Words can be fetched with filtering - by bank`() {
                val bankOne = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val bankTwo = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                wordSeeder.seedMultipleEntitiesForUser(
                    amount = 10,
                    userId = authenticatedUser.userInfo.id,
                    bankId = bankOne.id,
                    language = learningLanguage
                )

                wordSeeder.seedMultipleEntitiesForUser(
                    amount = 10,
                    userId = authenticatedUser.userInfo.id,
                    bankId = bankTwo.id,
                    language = learningLanguage
                )

                val body = makeManyWordsRequest(
                    banksIds = setOf(bankOne.id!!),
                    perPage = 500
                )

                body.data.forEach {
                    it.bank?.name shouldBe bankOne.name
                }
            }

            @Test
            fun `200 - Words can be fetched with filtering - by bank group`() {
                val bankGroupOne = bankGroupSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val bankGroupTwo = bankGroupSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val bankOne = bankSeeder.seedOneEntityForUser(
                    user = authenticatedUser.userInfo,
                    bankGroup = bankGroupOne
                )

                val bankTwo = bankSeeder.seedOneEntityForUser(
                    user = authenticatedUser.userInfo,
                    bankGroup = bankGroupTwo
                )

                wordSeeder.seedMultipleEntitiesForUser(
                    amount = 24,
                    userId = authenticatedUser.userInfo.id,
                    bankId = bankOne.id,
                    language = learningLanguage
                )

                wordSeeder.seedMultipleEntitiesForUser(
                    amount = 5,
                    userId = authenticatedUser.userInfo.id,
                    bankId = bankTwo.id,
                    language = learningLanguage
                )

                val body = makeManyWordsRequest(
                    banksGroupsIds = setOf(bankGroupOne.id!!),
                    perPage = 500
                )

                body.data.forEach {
                    it.bank?.bankGroup?.name shouldBe bankGroupOne.name
                }
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            private fun makeManyWordsRequestUnsafe(
                page: Any? = null,
                perPage: Any? = null,

                language: Any? = learningLanguage,
                wordType: Any? = null,
                wordTypes: Any? = null,
                searchingPhrase: Any? = null,
                bookmarked: Any? = null,
                mastered: Any? = null,
                due: Any? = null,
                wordExtraMark: Any? = null,
                wordExtraMarks: Any? = null,

                banksIds: Any? = null,
                bankGroupsIds: Any? = null,

                sortDirection: Any? = null,
                sortBy: Any? = null,
                user: MockedAuthenticatedUser? = authenticatedUser,
                expectedStatus: HttpStatus = HttpStatus.BAD_REQUEST
            ): APIClientResponse<PaginatedDataResponse<WordListItem>?> {
                val request = UnsafeGetManyWordsRequest(
                    language = language,
                    page = page,
                    perPage = perPage,
                    wordType = wordType,
                    wordTypes = wordTypes,
                    mastered = mastered,
                    due = due,
                    wordExtraMark = wordExtraMark,
                    wordExtraMarks = wordExtraMarks,
                    bookmarked = bookmarked,
                    searchingPhrase = searchingPhrase,
                    banksIds = banksIds,
                    bankGroupsIds = bankGroupsIds,
                    sortDirection = sortDirection,
                    sortBy = sortBy
                )

                val response = wordsAPIClient.searchWords(
                    body = request,
                    user = user
                )

                response.status shouldBe expectedStatus
                return response
            }


            @Test
            fun `401 - Anonymous user cannot fetch words`() {
                makeManyWordsRequestUnsafe(user = null, expectedStatus = HttpStatus.UNAUTHORIZED)
            }

            @Test
            fun `400 - Words cannot be fetched without a language specified`() {
                makeManyWordsRequestUnsafe(language = null)
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - page`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    page = parameter
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - perPage`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    perPage = parameter
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - sortBy`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    sortBy = parameter
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["desc", "asc", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - sortDirection`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    sortDirection = parameter
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - wordType`() {
                makeManyWordsRequestUnsafe(
                    wordType = "abc"
                )
            }

            @Test
            fun `400 - Words cannot be fetched with invalid param - searchPhrase too long`() {
                makeManyWordsRequestUnsafe(
                    searchingPhrase = "x".repeat(65)
                )
            }

            @Test
            fun `400 - Words cannot be fetched with invalid param - searchPhrase too short`() {
                makeManyWordsRequestUnsafe(
                    searchingPhrase = "x".repeat(0)
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - extraMark`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    wordExtraMark = parameter
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - bookmarked`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    bookmarked = parameter
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - mastered`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    mastered = parameter
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - due`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    due = parameter
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - banksIds - non list `(parameter: String) {
                makeManyWordsRequestUnsafe(
                    banksIds = parameter
                )
            }

            @Test
            fun `400 - Words cannot be fetched with invalid param - banksIds - list of non uuids`() {
                makeManyWordsRequestUnsafe(
                    banksIds = listOf("abc", "def")
                )
            }

            @Test
            fun `400 - Words cannot be fetched with invalid param - banksIds - list uuids with duplicates`() {
                val generatedUUID = UUID.randomUUID()

                makeManyWordsRequestUnsafe(
                    banksIds = listOf(generatedUUID, generatedUUID)
                )
            }

            @ParameterizedTest
            @ValueSource(strings = ["-1", "0.5", "1.5", "abc"])
            fun `400 - Words cannot be fetched with invalid param - bankGroupsIds - non list`(parameter: String) {
                makeManyWordsRequestUnsafe(
                    bankGroupsIds = parameter
                )
            }

            @Test
            fun `400 - Words cannot be fetched with invalid param - bankGroupsIds - list of non uuids`() {
                makeManyWordsRequestUnsafe(
                    bankGroupsIds = listOf("abc", "def")
                )
            }

            @Test
            fun `400 - Words cannot be fetched with invalid param - bankGroupsIds - list uuids with duplicates`() {
                val generatedUUID = UUID.randomUUID()

                makeManyWordsRequestUnsafe(
                    bankGroupsIds = listOf(generatedUUID, generatedUUID)
                )
            }

        }
    }

    @Nested
    @DisplayName("[GET] /api/v1/words/{id} - get a single word")
    inner class GetSingleWords {
        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - Word without bank can be fetched by its owner`() {
                val wordEntity: WordEntity = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)

                val response = wordsAPIClient.getWord(
                    id = wordEntity.id!!,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null

                val fetchedWord = response.body!!
                fetchedWord.id shouldBe wordEntity.id
            }

            @Test
            fun `200 - Word with bank but without bank group can be fetched by its owner`() {
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val wordWithBank = wordSeeder.seedOneEntityForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = bank.id
                )

                val response = wordsAPIClient.getWord(
                    id = wordWithBank.id!!,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null

                val fetchedWord = response.body!!
                fetchedWord.id shouldBe wordWithBank.id
                fetchedWord.bank shouldNotBe null
                fetchedWord.bank?.name shouldBe bank.name
                fetchedWord.bank?.bankGroup shouldBe null
            }

            @Test
            fun `200 - Word with bank and bank group can be fetched by its owner`() {
                val bankGroup = bankGroupSeeder.seedOneEntityForUser(authenticatedUser.userInfo)
                val bank = bankSeeder.seedOneEntityForUser(
                    user = authenticatedUser.userInfo,
                    bankGroup = bankGroup
                )

                val wordWithBankAndGroup = wordSeeder.seedOneEntityForUser(
                    userId = authenticatedUser.userInfo.id,
                    bankId = bank.id
                )

                val response = wordsAPIClient.getWord(
                    id = wordWithBankAndGroup.id!!,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null

                val fetchedWord = response.body!!
                fetchedWord.id shouldBe wordWithBankAndGroup.id
                fetchedWord.bank shouldNotBe null
                fetchedWord.bank?.name shouldBe bank.name
                fetchedWord.bank?.bankGroup shouldNotBe null
                fetchedWord.bank?.bankGroup?.name shouldBe bankGroup.name
            }

            @Test
            fun `200 - Word with details can be fetched and details are included in response`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)

                // Create word details
                val createDetailsRequest = CreateWordDetailsRequest(
                    useCases = setOf("noun", "verb"),
                    synonyms = setOf("happy", "joyful"),
                    antonyms = setOf("sad", "unhappy"),
                    commonMistakes = setOf("Don't confuse with 'glad'"),
                    exampleSentences = setOf(
                        ExampleSentence(
                            sentence = "I am very happy today",
                            translation = "Jestem bardzo szczęśliwy dzisiaj"
                        )
                    ),
                    collocations = setOf(
                        WordCollocation(
                            phrase = "happy birthday",
                            translation = "wszystkiego najlepszego",
                            frequency = WordCollocationFrequency.VERY_COMMON
                        )
                    ),
                    pronunciation = null,
                    grammar = null,
                    culturalNotes = "Used commonly in everyday conversation",
                    learningTips = "Remember the double 'p'"
                )

                val detailsCreated = wordDetailsAPIClient.createWordDetails(
                    wordId = word.id!!,
                    body = createDetailsRequest,
                    user = authenticatedUser
                )
                detailsCreated.status shouldBe HttpStatus.CREATED

                // Fetch the word and verify details are included
                val response = wordsAPIClient.getWord(
                    id = word.id,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null

                val fetchedWord = response.body!!
                fetchedWord.id shouldBe word.id
                fetchedWord.details shouldNotBe null

                // Verify details content (compact version - no id, wordId, userId, timestamps)
                val details = fetchedWord.details!!
                details.useCases shouldBe setOf("noun", "verb")
                details.synonyms shouldBe setOf("happy", "joyful")
                details.antonyms shouldBe setOf("sad", "unhappy")
                details.commonMistakes shouldBe setOf("Don't confuse with 'glad'")
                details.exampleSentences.size shouldBe 1
                details.exampleSentences.first().sentence shouldBe "I am very happy today"
                details.collocations.size shouldBe 1
                details.collocations.first().phrase shouldBe "happy birthday"
                details.culturalNotes shouldBe "Used commonly in everyday conversation"
                details.learningTips shouldBe "Remember the double 'p'"
            }

            @Test
            fun `200 - Word without details can be fetched and details field is null`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)

                val response = wordsAPIClient.getWord(
                    id = word.id!!,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null

                val fetchedWord = response.body!!
                fetchedWord.id shouldBe word.id
                fetchedWord.details shouldBe null
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - Anonymous user cannot fetch a word`() {
                val word = seedWordOfOtherUser()

                val response = wordsAPIClient.getWord(
                    id = word.id!!,
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `404 - Word cannot be fetched by other user than the one who created it`() {
                val anotherUser = seedOtherUser()
                val word = wordSeeder.seedOneEntityForUser(anotherUser.id!!)

                val response = wordsAPIClient.getWord(
                    id = word.id!!,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `404 - Word cannot be fetched if it does not exist`() {
                val response = wordsAPIClient.getWord(
                    id = UUID.randomUUID(),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @ParameterizedTest
            @ValueSource(strings = ["abc", "-1", "123123123"])
            fun `400 - Word cannot be fetched if id is not a valid UUID`(id: String) {
                val response = wordsAPIClient.get(
                    url = "/api/v1/words/$id",
                    user = authenticatedUser,
                    responseBodyType = object : ParameterizedTypeReference<SingleWordResponse>() {}
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }
        }
    }

    @Nested
    @DisplayName("[POST] /api/v1/words/ - create a word")
    inner class CreateWordTests {
        private fun createDefaultWordRequest(
            bankId: UUID? = null,
            bankToCreate: CreateBankRequest? = null,
            extraMark: WordExtraMark? = WordExtraMark.SLANG
        ): CreateWordRequest {
            return CreateWordRequest(
                sourceWord = "word in english",
                translation = "slowo po polsku",
                definition = "definition",
                type = WordType.NOUN,
                extraMark = extraMark,
                language = LanguageName.ENGLISH,
                bankId = bankId,
                bankToCreate = bankToCreate
            )
        }

        private fun assertWordCreatedSuccessfully(
            response: APIClientResponse<WordDTO?>,
            expectedBankId: UUID? = null
        ): WordEntity {
            response.status shouldBe HttpStatus.CREATED
            response.body shouldNotBe null

            val createdWord = response.body!!
            createdWord.userId shouldBe authenticatedUser.userInfo.id

            // Verify word exists in database
            val wordEntity = wordRepository.findByIdAndUserId(
                id = createdWord.id,
                userId = authenticatedUser.userInfo.id
            ).block()

            wordEntity shouldNotBe null
            wordEntity!!.sourceWord shouldBe "word in english"
            wordEntity.translation shouldBe "slowo po polsku"
            wordEntity.definition shouldBe "definition"

            if (expectedBankId != null) {
                wordEntity.bankId shouldBe expectedBankId
            }

            return wordEntity
        }

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `201 - Word can be created without bank being specified`() {
                val request = createDefaultWordRequest()
                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                assertWordCreatedSuccessfully(response)
            }


            @Test
            fun `201 - Word can be created and assigned to an existing bank`() {
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val request = createDefaultWordRequest(bankId = bank.id)
                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                assertWordCreatedSuccessfully(response, expectedBankId = bank.id)
            }

            @Test
            fun `201 - Word and a bank can be created at the same time`() {
                val request = createDefaultWordRequest(
                    bankToCreate = CreateBankRequest(
                        name = "Test Bank",
                        description = "Test Bank Description"
                    )
                )
                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                val wordEntity = assertWordCreatedSuccessfully(response)

                wordEntity.bankId shouldNotBe null

                val createdBank = bankService.findByIdOrFail(
                    id = wordEntity.bankId!!,
                    userId = authenticatedUser.userInfo.id
                ).block()

                createdBank shouldNotBe null
            }

            @Test
            fun `201 - Word can be create with no extra mark specified`() {
                val request = createDefaultWordRequest(extraMark = null)
                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                assertWordCreatedSuccessfully(response)
                response.body!!.extraMark shouldBe null
            }

            @Test
            fun `201 - Word is created with the language from the request`() {
                val request = createDefaultWordRequest()

                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                response.status shouldBe HttpStatus.CREATED
                response.body shouldNotBe null
                response.body!!.language shouldBe LanguageName.ENGLISH
            }

            @Test
            fun `201 - sourceWord is stored lowercased`() {
                val request = createDefaultWordRequest().copy(sourceWord = "Word In English")
                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                response.status shouldBe HttpStatus.CREATED
                response.body!!.sourceWord shouldBe "word in english"

                val wordEntity = wordRepository.findByIdAndUserId(
                    id = response.body!!.id,
                    userId = authenticatedUser.userInfo.id,
                ).block()

                wordEntity!!.sourceWord shouldBe "word in english"
            }

            @Test
            fun `201 - Word can be created even with bank name identical to another bank name but for different user`() {
                val anotherUser = seedOtherUser()
                val bankOfAnotherUser = bankSeeder.seedOneEntityForUser(anotherUser)

                val request = createDefaultWordRequest(
                    bankToCreate = CreateBankRequest(
                        name = bankOfAnotherUser.name,
                        description = "Test Bank Description"
                    )
                )
                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                val wordEntity = assertWordCreatedSuccessfully(response)

                // Verify bank was created with the same name for different user
                wordEntity.bankId shouldNotBe null
                val createdBank = bankService.findByIdOrFail(
                    id = wordEntity.bankId!!,
                    userId = authenticatedUser.userInfo.id
                ).block()
                createdBank shouldNotBe null
                createdBank!!.name shouldBe bankOfAnotherUser.name
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `403 - Anonymous user cannot create a word`() {
                val request = createDefaultWordRequest()
                val response = wordsAPIClient.createWord(request, user = null)

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `400 - Word cannot be created with bankId and bankToCreate at the same time`() {
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val request = createDefaultWordRequest().copy(
                    bankId = bank.id,
                    bankToCreate = CreateBankRequest(
                        name = "Test Bank",
                        description = "Test Bank Description"
                    )
                )

                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - Word cannot be created with bankToCreate name matching already existing bank name`() {
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val request = createDefaultWordRequest().copy(
                    bankToCreate = CreateBankRequest(
                        name = bank.name,
                        description = "Test Bank Description"
                    )
                )

                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `404 - Word cannot be created with bankId referring to a bank of another user`() {
                val anotherUser = seedOtherUser()
                val bankOfAnotherUser = bankSeeder.seedOneEntityForUser(anotherUser)

                val request = createDefaultWordRequest(
                    bankId = bankOfAnotherUser.id
                )

                val response = wordsAPIClient.createWord(request, user = authenticatedUser)

                response.status shouldBe HttpStatus.NOT_FOUND
            }
        }
    }

    @Nested
    @DisplayName("[PATCH] /api/v1/words/{id} - update a word")
    inner class UpdateWordTests {
        private fun createDefaultUpdateWordRequest(
            bankId: UUID? = null,
            bankToCreate: CreateBankRequest? = null
        ): UpdateWordRequest {
            return UpdateWordRequest(
                sourceWord = "UPDATED word in foreign language",
                translation = "UPDATED word in native language",
                definition = "UPDATED definition",
                type = WordType.VERB,
                extraMark = WordExtraMark.SLANG,
                language = LanguageName.SLOVENIAN,
                bankId = bankId,
                bankToCreate = bankToCreate
            )
        }

        private fun assertWordUpdatedSuccessfully(
            response: APIClientResponse<WordDTO?>,
            originalWord: WordEntity,
            updateRequest: UpdateWordRequest
        ): WordEntity {
            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null

            val updatedWord = response.body!!
            updatedWord.userId shouldBe authenticatedUser.userInfo.id
            updatedWord.id shouldBe originalWord.id

            // Verify word exists in database
            val wordEntity = wordRepository.findByIdAndUserId(
                id = updatedWord.id,
                userId = authenticatedUser.userInfo.id
            ).block()

            wordEntity shouldNotBe null

            // Check the updated fields
            wordEntity!!.sourceWord shouldBe (
                updateRequest.sourceWord ?: originalWord.sourceWord
            ).lowercase()
            wordEntity.translation shouldBe (updateRequest.translation ?: originalWord.translation)
            wordEntity.definition shouldBe (updateRequest.definition ?: originalWord.definition)
            wordEntity.type shouldBe (updateRequest.type ?: originalWord.type)
            wordEntity.extraMark shouldBe (updateRequest.extraMark ?: originalWord.extraMark)
            wordEntity.language shouldBe (updateRequest.language ?: originalWord.language)
            wordEntity.language shouldBe (updateRequest.language ?: originalWord.language)

            return wordEntity
        }

        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - Word can be updated`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val updateRequest = createDefaultUpdateWordRequest()

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                assertWordUpdatedSuccessfully(response, word, updateRequest)
            }

            @Test
            fun `200 - sourceWord is stored lowercased on update`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val updateRequest = createDefaultUpdateWordRequest().copy(sourceWord = "MiXeD CaSe WoRd")

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser,
                )

                response.status shouldBe HttpStatus.OK
                response.body!!.sourceWord shouldBe "mixed case word"
            }

            @Test
            fun `200 - Word can be updated with bankToCreate name identical to another bank name but for different user`() {
                val anotherUser = seedOtherUser()
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val bankOfAnotherUser = bankSeeder.seedOneEntityForUser(anotherUser)

                val updateRequest = createDefaultUpdateWordRequest(
                    bankToCreate = CreateBankRequest(
                        name = bankOfAnotherUser.name,
                        description = "Test Bank Description"
                    )
                )

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                val updatedWordEntity = assertWordUpdatedSuccessfully(response, word, updateRequest)

                // Verify bank was created with the same name for different user
                updatedWordEntity.bankId shouldNotBe null
                val createdBank = bankService.findByIdOrFail(
                    id = updatedWordEntity.bankId!!,
                    userId = authenticatedUser.userInfo.id
                ).block()
                createdBank shouldNotBe null
                createdBank!!.name shouldBe bankOfAnotherUser.name
            }

            @Test
            fun `200 - Word can be updated with only one field being specified`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val updateRequest = UpdateWordRequest(sourceWord = "new origin")

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                assertWordUpdatedSuccessfully(response, word, updateRequest)
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - Anonymous user cannot update a word`() {
                val word = seedWordOfOtherUser()
                val updateRequest = createDefaultUpdateWordRequest()

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `400 - Word cannot be updated with bankId and bankToCreate at the same time`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val updateRequest = createDefaultUpdateWordRequest().copy(
                    bankId = bank.id,
                    bankToCreate = CreateBankRequest(
                        name = "Test Bank",
                        description = "Test Bank Description"
                    )
                )

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - Word cannot be updated with bankToCreate name matching already existing bank name`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val bank = bankSeeder.seedOneEntityForUser(authenticatedUser.userInfo)

                val updateRequest = createDefaultUpdateWordRequest().copy(
                    bankToCreate = CreateBankRequest(
                        name = bank.name,
                        description = "Test Bank Description"
                    )
                )

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `404 - Word cannot be updated with bankId referring to a bank of another user`() {
                val anotherUser = seedOtherUser()
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val bankOfAnotherUser = bankSeeder.seedOneEntityForUser(anotherUser)

                val updateRequest = createDefaultUpdateWordRequest(bankId = bankOfAnotherUser.id)

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `404 - Word cannot be updated with bankId referring to a bank that does not exist`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val updateRequest = createDefaultUpdateWordRequest(bankId = UUID.randomUUID())

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `400 - Word cannot be updated with bankToCreate name that is empty`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id)
                val updateRequest = createDefaultUpdateWordRequest().copy(
                    bankToCreate = CreateBankRequest(
                        name = "",
                        description = "Test Bank Description"
                    )
                )

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `404 - Word cannot be updated by other user than the one who created it`() {
                val anotherUser = seedOtherUser()
                val word = wordSeeder.seedOneEntityForUser(anotherUser.id!!)
                val updateRequest = createDefaultUpdateWordRequest()

                val response = wordsAPIClient.updateWord(
                    id = word.id!!,
                    body = updateRequest,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }
        }
    }

    @Nested
    @DisplayName("[DELETE] /api/v1/words/{id} - delete a word")
    inner class DeleteWordTests {
        @Nested
        @DisplayName("Positive")
        inner class Positive {
            @Test
            fun `200 - Word can be deleted`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id, bankId = null)

                // Verify word exists before deletion
                val wordBeforeDelete = wordRepository.findByIdAndUserId(
                    id = word.id!!,
                    userId = authenticatedUser.userInfo.id
                ).block()
                wordBeforeDelete shouldNotBe null

                val response = wordsAPIClient.deleteWord(
                    id = word.id,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK

                // Verify word was deleted
                val wordAfterDelete = wordRepository.findByIdAndUserId(
                    id = word.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                wordAfterDelete shouldBe null
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - Word cannot be deleted by an anonymous user`() {
                val word = wordSeeder.seedOneEntityForUser(authenticatedUser.userInfo.id, bankId = null)

                // Verify word exists before deletion attempt
                val wordBeforeDelete = wordRepository.findByIdAndUserId(
                    id = word.id!!,
                    userId = authenticatedUser.userInfo.id
                ).block()
                wordBeforeDelete shouldNotBe null

                val response = wordsAPIClient.deleteWord(
                    id = word.id,
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED

                // Verify word still exists after failed deletion
                val wordAfterDelete = wordRepository.findByIdAndUserId(
                    id = word.id,
                    userId = authenticatedUser.userInfo.id
                ).block()
                wordAfterDelete shouldNotBe null
            }

            @Test
            fun `404 - Word can be deleted only by its owner`() {
                val anotherUser = seedOtherUser()
                val word = wordSeeder.seedOneEntityForUser(anotherUser.id!!, bankId = null)

                // Verify word exists for the other user
                val wordBeforeDelete = wordRepository.findByIdAndUserId(
                    id = word.id!!,
                    userId = anotherUser.id
                ).block()
                wordBeforeDelete shouldNotBe null

                val response = wordsAPIClient.deleteWord(
                    id = word.id,
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND

                // Verify word still exists for the other user
                val wordAfterDelete = wordRepository.findByIdAndUserId(
                    id = word.id,
                    userId = anotherUser.id
                ).block()
                wordAfterDelete shouldNotBe null
            }

            @Test
            fun `404 - Cannot remove non existing word`() {
                val response = wordsAPIClient.deleteWord(
                    id = UUID.randomUUID(),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }
        }
    }

    @Nested
    @DisplayName("[POST] /api/v1/words/defined - look up defined words")
    inner class LookupDefinedWordsTests {
        @Test
        fun `200 - returns only words this user already has defined in that language`() {
            wordsAPIClient.createWord(
                body = CreateWordRequest(
                    sourceWord = "Daring",
                    translation = "śmiałość",
                    definition = "Willingness to take risks",
                    type = WordType.NOUN,
                    extraMark = null,
                    language = LanguageName.ENGLISH,
                    bankId = null,
                    bankToCreate = null,
                ),
                user = authenticatedUser,
            ).status shouldBe HttpStatus.CREATED

            val response = wordsAPIClient.lookupDefinedWords(
                body = LookupDefinedWordsRequest(
                    language = LanguageName.ENGLISH,
                    sourceWords = listOf("daring", "Temerity", "  DARING  "),
                ),
                user = authenticatedUser,
            )

            response.status shouldBe HttpStatus.OK
            response.body!!.words.map { it.sourceWord } shouldContainExactlyInAnyOrder listOf("daring")
        }

        @Test
        fun `200 - does not return the same source word stored in another language`() {
            wordsAPIClient.createWord(
                body = CreateWordRequest(
                    sourceWord = "Daring",
                    translation = "śmiałość",
                    definition = "Willingness to take risks",
                    type = WordType.NOUN,
                    extraMark = null,
                    language = LanguageName.ENGLISH,
                    bankId = null,
                    bankToCreate = null,
                ),
                user = authenticatedUser,
            ).status shouldBe HttpStatus.CREATED

            val response = wordsAPIClient.lookupDefinedWords(
                body = LookupDefinedWordsRequest(
                    language = LanguageName.POLISH,
                    sourceWords = listOf("Daring"),
                ),
                user = authenticatedUser,
            )

            response.status shouldBe HttpStatus.OK
            response.body!!.words shouldBe emptyList()
        }
    }
}
