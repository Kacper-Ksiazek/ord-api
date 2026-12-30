package com.ord.controllers.games.words_typing_game

import com.ord.config.GamesConfig
import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.ControllerTestBase
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.core.user.model.UserMapper
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.core.word.repositories.WordRepository
import com.ord.features.game.model.ongoing_game.OngoingGameMapper
import com.ord.features.game.model.ongoing_game.OngoingWordsTypingGameDTO
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameGrade
import com.ord.features.game.model.ongoing_game.enums.GameType
import com.ord.features.game.repositories.FinishedGameRepository
import com.ord.features.game.repositories.OngoingGameRepository
import com.ord.features.game.services.OngoingGameService
import com.ord.features.game.variants.shared.dto.api_requests.StartGameRequest
import com.ord.features.game.variants.shared.dto.api_requests.UnsafeStartGameRequestData
import com.ord.features.game.variants.shared.dto.api_requests.helpers.WordUserAnswer
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import com.ord.features.game.variants.words_typing.dto.api_requests.FinishWordsTypingGameRequest
import com.ord.features.game.variants.words_typing.dto.api_responses.FinishedWordsTypingGameResponse
import com.ord.features.game.variants.words_typing.dto.api_responses.StartedWordsTypingGameResponse
import com.ord.features.progress.model.enums.ActivityEventKind
import com.ord.features.progress.repository.ProgressRepository
import com.ord.seeders.factories.WordFactory
import com.ord.seeders.factories.WordProgressFactory
import com.ord.testing_utils.api.clients.games.WordsTypingGameAPIClient
import com.ord.testing_utils.dto.AlteredWordProperAnswer
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import com.ord.testing_utils.dto.toRequestBody
import com.ord.testing_utils.extensions.*
import com.ord.testing_utils.mocks.games.WordsTypingGameMocker
import com.ord.utils.resource_readers.loadWordsFromResourceFile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import reactor.core.publisher.Mono
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors

@DisplayName("- WordsTypingGameController")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000") // 3 minutes
class TestWordsTypingGameFacade @Autowired constructor(
    private val progressRepository: ProgressRepository,
    private val wordMockFactory: WordFactory,
    private val userMapper: UserMapper,
    private val wordRepository: WordRepository,
    private val wordProgressRepository: WordProgressRepository,
    private val wordProgressFactory: WordProgressFactory,
    private val ongoingGameMapper: OngoingGameMapper,
    private val ongoingGameRepository: OngoingGameRepository,
    private val finishedGameRepository: FinishedGameRepository,
    private val ongoingGameService: OngoingGameService,
    userRepository: UserRepository,
    webClient: WebTestClient,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : ControllerTestBase(
    webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {
    private val wordsTypingGameAPIClient = WordsTypingGameAPIClient(webClient)

    private val wordsTypingGameMocker = WordsTypingGameMocker(
        apiClient = wordsTypingGameAPIClient,
        ongoingGameMapper = ongoingGameMapper,
        ongoingGameRepository = ongoingGameRepository,
        wordMockFactory = wordMockFactory,
        wordRepository = wordRepository,
        wordProgressRepository = wordProgressRepository,
        wordProgressFactory = wordProgressFactory,
    )

    @Nested
    @DisplayName("[POST] /api/v1/games/words-typing - start a new words typing game")
    inner class StartWordsTypingGame {

        @RepeatedTest(100)
        @Disabled("This test is disabled for automatic execution. Run manually when needed.")
        fun `Words typing game can be properly stared - function encapsulates the entire process`() {
            val authenticatedUser = mockAuthenticatedUser()

            loadWordsFromResourceFile(
                userId = authenticatedUser.userInfo.id,
                wordsRepository = wordRepository,
                wordProgressRepository = wordProgressRepository,
                wordProgressFactory = wordProgressFactory,
            )

            val gameResponse = wordsTypingGameAPIClient.startGame(
                body = StartGameRequest(
                    language = LanguageName.ENGLISH,
                    difficulty = GameDifficulty.HARD
                ),
                user = authenticatedUser
            )

            gameResponse.status shouldBe HttpStatus.OK
            gameResponse.body shouldNotBe null

            val gameSentToUser = gameResponse.body!!

            val gameSavedInDb: OngoingWordsTypingGameDTO = ongoingGameMapper.toWordsTypingDTO(
                entity = ongoingGameRepository.findById(gameSentToUser.gameId).block()!!
            )

            with(gameSavedInDb.properAnswers.values) {
                this.distinct().size shouldBe this.size
            }

            gameSavedInDb.id shouldBe gameSentToUser.gameId

            with(gameSavedInDb) {
                type shouldBe GameType.WORDS_TYPING
                language shouldBe LanguageName.ENGLISH
                difficulty shouldBe GameDifficulty.HARD

                userId shouldBe authenticatedUser.userInfo.id
            }

            gameSavedInDb.properAnswers.size shouldBe gameSentToUser.instruction.size

            gameSavedInDb.properAnswers.entries.forEach { (questionId, answer) ->
                with(gameSentToUser.instruction.find { it.id == questionId }) {
                    this shouldNotBe null
                    this!!.word.length shouldBe answer.length
                }
            }
        }

        @Nested
        @DisplayName("Positive")
        @TestInstance(TestInstance.Lifecycle.PER_CLASS)
        inner class Positive {
            val authenticatedUser = mockAuthenticatedUser()

            lateinit var gameSavedInDb: OngoingWordsTypingGameDTO
            lateinit var gameSentToUser: StartedWordsTypingGameResponse

            @BeforeAll
            fun beforeAll() {
                loadWordsFromResourceFile(
                userId = authenticatedUser.userInfo.id,
                wordsRepository = wordRepository,
                wordProgressRepository = wordProgressRepository,
                wordProgressFactory = wordProgressFactory,
            )

                val gameResponse = wordsTypingGameAPIClient.startGame(
                    body = StartGameRequest(
                        language = LanguageName.ENGLISH,
                        difficulty = GameDifficulty.HARD
                    ),
                    user = authenticatedUser
                )

                gameResponse.status shouldBe HttpStatus.OK
                gameResponse.body shouldNotBe null

                gameSentToUser = gameResponse.body!!
                gameSavedInDb = ongoingGameMapper.toWordsTypingDTO(
                    entity = ongoingGameRepository.findById(gameSentToUser.gameId).block()!!
                )
            }

            @Test
            fun `All words should be unique`() {
                with(gameSavedInDb.properAnswers.values) {
                    this.distinct().size shouldBe this.size
                }
            }

            @Test
            fun `Game returned in response is the game saved in the DB`() {
                gameSavedInDb.id shouldBe gameSentToUser.gameId
            }

            @Test
            fun `Game is properly saved in the DB`() {
                with(gameSavedInDb) {
                    type shouldBe GameType.WORDS_TYPING
                    language shouldBe LanguageName.ENGLISH
                    difficulty shouldBe GameDifficulty.HARD

                    userId shouldBe authenticatedUser.userInfo.id
                }
            }

            @Test
            fun `Proper answers are correctly saved in the DB`() {
                gameSavedInDb.properAnswers.size shouldBe gameSentToUser.instruction.size

                gameSavedInDb.properAnswers.entries.forEach { (questionId, answer) ->
                    with(gameSentToUser.instruction.find { it.id == questionId }) {
                        this shouldNotBe null
                        this!!.word.length shouldBe answer.length
                    }
                }
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {
            @Test
            fun `401 - Anonymous user cannot start a words typing game`() {
                val response = wordsTypingGameAPIClient.startGame(
                    body = StartGameRequest(
                        language = LanguageName.ENGLISH,
                        difficulty = GameDifficulty.HARD
                    ),
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `400 - User with no words assigned cannot start a words typing game`() {
                val authenticatedUser: MockedAuthenticatedUser = mockAuthenticatedUser()

                val response = wordsTypingGameAPIClient.startGame(
                    body = StartGameRequest(
                        language = LanguageName.ENGLISH,
                        difficulty = GameDifficulty.HARD
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - User with insufficient number of words assigned cannot start a words typing game`() {
                val requiredNumberOfWords = 12

                val authenticatedUser: MockedAuthenticatedUser = mockAuthenticatedUser()

                loadWordsFromResourceFile(
                    userId = authenticatedUser.userInfo.id,
                    wordsRepository = wordRepository,
                    wordProgressRepository = wordProgressRepository,
                    wordProgressFactory = wordProgressFactory,
                    numberOfWordsToLoad = requiredNumberOfWords - 1
                )

                val response = wordsTypingGameAPIClient.startGame(
                    body = StartGameRequest(
                        language = LanguageName.ENGLISH,
                        difficulty = GameDifficulty.HARD
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - User with no proficiency in the language cannot start a words typing game`() {
                val unknownForUserLanguage = LanguageName.ITALIAN

                val authenticatedUser: MockedAuthenticatedUser = mockAuthenticatedUser(
                    languages = mapOf(
                        LanguageName.ENGLISH to LanguageProficiencyLevel.A1
                    )
                )

                loadWordsFromResourceFile(
                userId = authenticatedUser.userInfo.id,
                wordsRepository = wordRepository,
                wordProgressRepository = wordProgressRepository,
                wordProgressFactory = wordProgressFactory,
            )

                val response = wordsTypingGameAPIClient.startGame(
                    body = StartGameRequest(
                        language = unknownForUserLanguage,
                        difficulty = GameDifficulty.HARD
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - Cannot start a game without providing difficulty`() {
                val authenticatedUser: MockedAuthenticatedUser = mockAuthenticatedUser(
                    languages = mapOf(
                        LanguageName.ENGLISH to LanguageProficiencyLevel.C1
                    )
                )

                loadWordsFromResourceFile(
                userId = authenticatedUser.userInfo.id,
                wordsRepository = wordRepository,
                wordProgressRepository = wordProgressRepository,
                wordProgressFactory = wordProgressFactory,
            )

                val response = wordsTypingGameAPIClient.post(
                    url = "/api/v1/games/words-typing/start",
                    body = UnsafeStartGameRequestData(
                        language = LanguageName.ENGLISH,
                        difficulty = null
                    ),
                    user = authenticatedUser,
                    responseBodyType = object :
                        ParameterizedTypeReference<StartedWordsTypingGameResponse>() {}
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - Cannot start a game without providing language`() {
                val authenticatedUser: MockedAuthenticatedUser = mockAuthenticatedUser(
                    languages = mapOf(
                        LanguageName.ENGLISH to LanguageProficiencyLevel.C1
                    )
                )

                loadWordsFromResourceFile(
                userId = authenticatedUser.userInfo.id,
                wordsRepository = wordRepository,
                wordProgressRepository = wordProgressRepository,
                wordProgressFactory = wordProgressFactory,
            )

                val response = wordsTypingGameAPIClient.post(
                    url = "/api/v1/games/words-typing/start",
                    body = UnsafeStartGameRequestData(
                        language = null,
                        difficulty = GameDifficulty.HARD
                    ),
                    user = authenticatedUser,
                    responseBodyType = object :
                        ParameterizedTypeReference<StartedWordsTypingGameResponse>() {}
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }
        }

    }

    @Nested
    @DisplayName("[POST] /api/v1/games/words-typing/finish - finish an ongoing words typing game")
    inner class FinishWordsTypingGame {

        @Nested
        @DisplayName("Positive")
        @TestInstance(TestInstance.Lifecycle.PER_CLASS)
        inner class Positive {
            lateinit var authenticatedUser: MockedAuthenticatedUser
            lateinit var gameSavedInDb: OngoingWordsTypingGameDTO

            @BeforeEach
            fun beforeAll() {
                authenticatedUser = mockAuthenticatedUser()

                val a = wordsTypingGameMocker.mockFromJsonSource(
                    userId = authenticatedUser.userInfo.id,
                )

                gameSavedInDb = ongoingGameMapper.toWordsTypingDTO(
                    entity = ongoingGameRepository.findById(a.first.id).block()!!
                )
            }

            private fun getPerfectAnswersForQuestions(
                numberOfProperAnswers: Int? = null
            ): Set<WordUserAnswer> {
                return gameSavedInDb.properAnswers.getPerfectAnswersForQuestions(
                    numberOfProperAnswers
                )
            }

            private fun finishWordsTypingGame(
                gameId: UUID = gameSavedInDb.id,
                numberOfProperAnswers: Int? = null,
                answers: Set<WordUserAnswer> = getPerfectAnswersForQuestions(
                    numberOfProperAnswers
                )
            ): FinishedWordsTypingGameResponse {
                val response = wordsTypingGameAPIClient.finishGame(
                    body = FinishWordsTypingGameRequest(
                        gameId = gameId,
                        duration = "00:10:00",
                        answers = answers
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null

                return response.body!!
            }

            private fun assertGameCompletedXp(flawless: Boolean) {
                progressRepository.assertGameCompletedEvent(
                    userId = authenticatedUser.userInfo.id,
                    language = gameSavedInDb.language,
                    difficulty = gameSavedInDb.difficulty,
                    flawless = flawless,
                )
            }

            private fun assertPointsForMistakesWereAssignedProperly(
                response: FinishedWordsTypingGameResponse,
                alteredAnswers: Set<AlteredWordProperAnswer>
            ) {
                response.reviewedAnswers.assertPointsForMistakesWereAssignedProperly(alteredAnswers)
            }

            private fun assertWordMasteryWasUpdatedProperly(
                response: FinishedWordsTypingGameResponse,
                alteredAnswers: Set<AlteredWordProperAnswer> = emptySet()
            ) {
                wordProgressRepository.assertWordMasteryWasUpdatedProperly(
                    words = gameSavedInDb.properAnswers.values.toSet(),
                    language = gameSavedInDb.language,
                    userId = authenticatedUser.userInfo.id,
                    properAnswers = response.reviewedAnswers,
                    alteredAnswers = alteredAnswers
                )
            }

            @Test
            fun `200 - Ongoing game should be removed and finished game should be created instead`() {
                finishedGameRepository
                    .findAllByUserId(authenticatedUser.userInfo.id)
                    .collectList()
                    .block()!!
                    .shouldHaveSize(0)

                ongoingGameRepository.findById(gameSavedInDb.id).block() shouldNotBe null

                finishWordsTypingGame()

                ongoingGameRepository.findById(gameSavedInDb.id).block() shouldBe null
                finishedGameRepository
                    .findAllByUserId(authenticatedUser.userInfo.id)
                    .collectList()
                    .block()!!
                    .shouldHaveSize(1)
            }

            @Test
            fun `Failure inside the claimed game rolls everything back - the game stays and progress is untouched`() {
                val userId = authenticatedUser.userInfo.id
                val progressBefore = wordProgressRepository.findAllByUserId(userId).collectList().block()!!
                progressBefore.isNotEmpty() shouldBe true

                shouldThrow<IllegalStateException> {
                    ongoingGameService.claimAndRun(gameSavedInDb) {
                        wordProgressRepository
                            .saveAll(progressBefore.map { it.copy(masteryLevel = 5, correctCount = 99) })
                            .then(Mono.error<Unit>(IllegalStateException("boom")))
                    }.block()
                }

                ongoingGameRepository.findById(gameSavedInDb.id).block() shouldNotBe null
                finishedGameRepository.findAllByUserId(userId).collectList().block()!!.shouldHaveSize(0)
                wordProgressRepository.findAllByUserId(userId).collectList().block()!!
                    .associate { it.id to (it.masteryLevel to it.correctCount) } shouldBe
                    progressBefore.associate { it.id to (it.masteryLevel to it.correctCount) }
                progressRepository.feedOf(userId, gameSavedInDb.language).shouldHaveSize(0)
            }

            @Test
            fun `200 - Parallel finishes of the same game pay out XP only once`() {
                val answers = getPerfectAnswersForQuestions()
                val executor = Executors.newFixedThreadPool(5)

                val statuses = try {
                    List(5) {
                        CompletableFuture.supplyAsync({
                            wordsTypingGameAPIClient.finishGame(
                                body = FinishWordsTypingGameRequest(
                                    gameId = gameSavedInDb.id,
                                    duration = "00:10:00",
                                    answers = answers
                                ),
                                user = authenticatedUser
                            ).status
                        }, executor)
                    }.map { it.get() }
                } finally {
                    executor.shutdown()
                }

                statuses.count { it == HttpStatus.OK } shouldBe 1
                finishedGameRepository
                    .findAllByUserId(authenticatedUser.userInfo.id)
                    .collectList()
                    .block()!!
                    .shouldHaveSize(1)
                assertGameCompletedXp(flawless = true)
            }

            @Test
            fun `200 - XP should be awarded after completing the game flawlessly`() {
                finishWordsTypingGame()

                assertGameCompletedXp(flawless = true)
            }

            @Test
            fun `200 - XP should be awarded after completing the game with mistakes`() {
                finishWordsTypingGame(
                    numberOfProperAnswers = 9
                )

                assertGameCompletedXp(flawless = false)
            }

            @Test
            fun `200 - Grade can be achieved - S`() {
                val response = finishWordsTypingGame()

                response.score shouldBe GamesConfig.GameScoring.MaxScore.WORDS_TYPING
                response.grade shouldBe GameGrade.S
            }

            @Test
            fun `200 - Reviewed answers expose display points that sum to score`() {
                val response = finishWordsTypingGame(numberOfProperAnswers = 9)

                response.reviewedAnswers.all {
                    it.pointsEarned != null && it.maxPoints != null && it.maxPoints!! > 0
                } shouldBe true
                response.reviewedAnswers.sumOf { it.pointsEarned!! } shouldBe response.score
                response.reviewedAnswers.sumOf { it.maxPoints!! } shouldBe response.maxScore
            }

            @Test
            fun `200 - Grade can be achieved - A`() {
                val response = finishWordsTypingGame(
                    numberOfProperAnswers = 15
                )

                response.grade shouldBe GameGrade.A
            }

            @Test
            fun `200 - Grade can be achieved - B`() {
                val response = finishWordsTypingGame(
                    numberOfProperAnswers = 12
                )

                response.grade shouldBe GameGrade.B
            }

            @Test
            fun `200 - Grade can be achieved - C`() {
                val response = finishWordsTypingGame(
                    numberOfProperAnswers = 10
                )

                response.grade shouldBe GameGrade.C
            }

            @Test
            fun `200 - Grade can be achieved - D`() {
                val response = finishWordsTypingGame(
                    numberOfProperAnswers = 0
                )

                response.grade shouldBe GameGrade.D
            }

            @Test
            fun `200 - Mistakes in user's answer should be corrected properly`() {
                val perfectAnswers: Set<WordUserAnswer> = getPerfectAnswersForQuestions()

                val alteredAnswers: Set<AlteredWordProperAnswer> = perfectAnswers.mockAnswersWithMistakes(
                    mistakes = mapOf(
                        WordAnswerScore.INCORRECT to 3,
                    )
                )

                val response = finishWordsTypingGame(
                    answers = alteredAnswers.toRequestBody(perfectAnswers)
                )

                assertPointsForMistakesWereAssignedProperly(response, alteredAnswers)
            }

            @Test
            fun `200 - Points should be properly assigned - CORRECT`() {
                val response = finishWordsTypingGame()

                assertWordMasteryWasUpdatedProperly(response)
            }

            @Test
            fun `200 - Points should be properly assigned - HALF_CORRECT`() {
                val perfectAnswers: Set<WordUserAnswer> = getPerfectAnswersForQuestions()

                val alteredAnswers: Set<AlteredWordProperAnswer> = perfectAnswers.mockAnswersWithMistakes(
                    mistakes = mapOf(
                        WordAnswerScore.HALF_CORRECT to 3,
                    )
                )

                val response = finishWordsTypingGame(
                    answers = alteredAnswers.toRequestBody(perfectAnswers)
                )

                assertWordMasteryWasUpdatedProperly(response)
            }

            @Test
            fun `200 - Points should be properly assigned - INCORRECT`() {
                val perfectAnswers: Set<WordUserAnswer> = getPerfectAnswersForQuestions()

                val alteredAnswers: Set<AlteredWordProperAnswer> = perfectAnswers.mockAnswersWithMistakes(
                    mistakes = mapOf(
                        WordAnswerScore.INCORRECT to 3,
                    )
                )

                val response = finishWordsTypingGame(
                    answers = alteredAnswers.toRequestBody(perfectAnswers)
                )

                assertWordMasteryWasUpdatedProperly(response)
            }

            @Test
            fun `200 - Points should be properly assigned - both HALF_CORRECT and INCORRECT`() {
                userRepository.deleteById(authenticatedUser.userInfo.id).block()
                authenticatedUser = mockAuthenticatedUser()

                gameSavedInDb = wordsTypingGameMocker
                    .mockFromJsonSource(
                        userId = authenticatedUser.userInfo.id,
                        difficulty = GameDifficulty.MEDIUM,
                    )
                    .first

                val perfectAnswers: Set<WordUserAnswer> = getPerfectAnswersForQuestions()
                val alteredAnswers: Set<AlteredWordProperAnswer> = perfectAnswers.mockAnswersWithMistakes(
                    mistakes = mapOf(
                        WordAnswerScore.HALF_CORRECT to 3,
                        WordAnswerScore.INCORRECT to 3,
                    )
                )

                val response = finishWordsTypingGame(
                    answers = alteredAnswers.toRequestBody(perfectAnswers)
                )

                assertWordMasteryWasUpdatedProperly(response)
            }

            @Test
            fun `200 - Words can be mastered`() {
                userRepository.deleteById(authenticatedUser.userInfo.id).block()
                authenticatedUser = mockAuthenticatedUser()

                gameSavedInDb = wordsTypingGameMocker
                    .mockFromJsonSource(
                        userId = authenticatedUser.userInfo.id,
                        difficulty = GameDifficulty.MEDIUM,
                    )
                    .first

                val words = wordRepository
                    .findAllByUserId(authenticatedUser.userInfo.id)
                    .collectList()
                    .block()!!

                val progressRecords = wordProgressRepository
                    .findAllByWordIdInAndUserId(words.map { it.id!! }.toSet(), authenticatedUser.userInfo.id)
                    .collectList()
                    .block()!!

                wordProgressRepository.saveAll(
                    progressRecords.map {
                        it.apply {
                            masteryLevel = GamesConfig.WordMastery.MAX_LEVEL - 1
                            nextReviewAt = Instant.now().minus(1, ChronoUnit.DAYS)
                        }
                    },
                ).collectList().block()

                val perfectAnswers: Set<WordUserAnswer> = getPerfectAnswersForQuestions()

                wordsTypingGameAPIClient.finishGame(
                    body = FinishWordsTypingGameRequest(
                        gameId = gameSavedInDb.id,
                        duration = "00:10:00",
                        answers = perfectAnswers
                    ),
                    user = authenticatedUser
                )

                val wordsUsedInGame = perfectAnswers.map { it.answer }.toSet()
                val gameWords = words.filter { it.sourceWord in wordsUsedInGame }
                gameWords.isNotEmpty() shouldBe true

                val progressByWordId = wordProgressRepository
                    .findAllByWordIdInAndUserId(gameWords.map { it.id!! }.toSet(), authenticatedUser.userInfo.id)
                    .collectList()
                    .block()!!
                    .associateBy { it.wordId }

                gameWords.forEach { word ->
                    val progress = progressByWordId[word.id!!]!!
                    progress.masteryLevel shouldBe GamesConfig.WordMastery.MAX_LEVEL
                    progress.masteredAt shouldNotBe null
                }

                progressRepository
                    .feedOf(authenticatedUser.userInfo.id, gameSavedInDb.language, ActivityEventKind.WORD_MASTERED)
                    .shouldHaveSize(gameWords.size)
            }
        }

        @Nested
        @DisplayName("Negative")
        inner class Negative {

            @Test
            fun `401 - Anonymous user cannot finish a words typing game`() {
                val response = wordsTypingGameAPIClient.finishGame(
                    body = FinishWordsTypingGameRequest(
                        gameId = UUID.randomUUID(),
                        duration = "00:10:00",
                        answers = emptySet()
                    ),
                    user = null
                )

                response.status shouldBe HttpStatus.UNAUTHORIZED
            }

            @Test
            fun `404 - User cannot finish a game that does not belong to them`() {
                val authenticatedUser: MockedAuthenticatedUser = mockAuthenticatedUser()
                val otherUser = seedOtherUser()

                val otherUserDTO = userMapper.toDTO(otherUser)

                val gameId: UUID = wordsTypingGameMocker
                    .mockFromJsonSource(
                        userId = otherUserDTO.id,
                        difficulty = GameDifficulty.MEDIUM,
                    )
                    .first.id

                val response = wordsTypingGameAPIClient.finishGame(
                    body = FinishWordsTypingGameRequest(
                        gameId = gameId,
                        duration = "00:30:00",
                        answers = emptySet()
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.NOT_FOUND
            }

            @Test
            fun `400 - Words typing game cannot be finished with user answer to single word over 255 characters long`() {
                val authenticatedUser: MockedAuthenticatedUser = mockAuthenticatedUser()

                val gameId: UUID = wordsTypingGameMocker
                    .mockFromJsonSource(
                        userId = authenticatedUser.userInfo.id,
                        difficulty = GameDifficulty.MEDIUM,
                    )
                    .first.id

                val response = wordsTypingGameAPIClient.finishGame(
                    body = FinishWordsTypingGameRequest(
                        gameId = gameId,
                        duration = "00:10:00",
                        answers = setOf(
                            WordUserAnswer(
                                id = UUID.randomUUID(),
                                answer = "x".repeat(256)
                            )
                        )
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }

            @Test
            fun `400 - Words typing game cannot be finished with duration not in a proper format`() {
                val authenticatedUser: MockedAuthenticatedUser = mockAuthenticatedUser()

                val gameId: UUID = wordsTypingGameMocker
                    .mockFromJsonSource(
                        userId = authenticatedUser.userInfo.id,
                        difficulty = GameDifficulty.MEDIUM,
                    )
                    .first.id

                val response = wordsTypingGameAPIClient.finishGame(
                    body = FinishWordsTypingGameRequest(
                        gameId = gameId,
                        duration = "not a number",
                        answers = setOf(
                            WordUserAnswer(
                                id = UUID.randomUUID(),
                                answer = "test"
                            )
                        )
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.BAD_REQUEST
            }
        }
    }
}