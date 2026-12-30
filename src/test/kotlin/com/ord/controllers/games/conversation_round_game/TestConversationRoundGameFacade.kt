package com.ord.controllers.games.conversation_round_game

import com.ord.config.GamesConfig
import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.security.UserRepository
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.core.word.repositories.WordRepository
import com.ord.features.conversation.models.conversation_ai_message_learning_tips.ConversationAIMessageLearningTipsMapper
import com.ord.features.conversation.models.conversation_user_message_analysis.ConversationUserMessageAnalysisMapper
import com.ord.features.conversation.repositories.ConversationAIMessageLearningTipsRepository
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
import com.ord.features.conversation.repositories.ConversationUserMessageAnalysisRepository
import com.ord.features.game.model.ongoing_game.OngoingGameMapper
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameGrade
import com.ord.features.game.model.ongoing_game.enums.GameResult
import com.ord.features.game.model.ongoing_game.enums.GameType
import com.ord.features.game.model.ongoing_game.json.ConversationRoundPendingCheck
import com.ord.features.game.model.ongoing_game.json.ConversationRoundProperAnswers
import com.ord.features.game.repositories.FinishedGameRepository
import com.ord.features.game.repositories.OngoingGameRepository
import com.ord.features.game.variants.conversation_round.dto.api_requests.FinishConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType.FILL_GAP
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType.FIX_MISTAKE
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType.SAME_RULE
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType.SAY_IT_BETTER
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import com.ord.features.progress.repository.ProgressRepository
import com.ord.seeders.factories.WordFactory
import com.ord.seeders.factories.WordProgressFactory
import com.ord.testing_utils.annotations.StubbedAiOnly
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import com.ord.testing_utils.extensions.assertGameCompletedEvent
import com.ord.testing_utils.extensions.feedOf
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Instant
import java.util.UUID

@DisplayName("- ConversationRoundGameController [POST] /api/v1/games/conversation-round/* - start, check-answer, finish")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
class TestConversationRoundGameFacade @Autowired constructor(
    private val finishedGameRepository: FinishedGameRepository,
    private val progressRepository: ProgressRepository,
    private val wordRepository: WordRepository,
    private val wordProgressRepository: WordProgressRepository,
    private val wordFactory: WordFactory,
    private val wordProgressFactory: WordProgressFactory,
    ongoingGameRepository: OngoingGameRepository,
    ongoingGameMapper: OngoingGameMapper,
    conversationRepository: ConversationRepository,
    conversationMessageRepository: ConversationMessageRepository,
    analysisRepository: ConversationUserMessageAnalysisRepository,
    learningTipsRepository: ConversationAIMessageLearningTipsRepository,
    analysisMapper: ConversationUserMessageAnalysisMapper,
    learningTipsMapper: ConversationAIMessageLearningTipsMapper,
    webClient: WebTestClient,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : ConversationRoundGameTestBase(
    repositories = ConversationRoundTestRepositories(
        conversations = conversationRepository,
        messages = conversationMessageRepository,
        analyses = analysisRepository,
        learningTips = learningTipsRepository,
        analysisMapper = analysisMapper,
        learningTipsMapper = learningTipsMapper
    ),
    ongoingGameRepository = ongoingGameRepository,
    ongoingGameMapper = ongoingGameMapper,
    webClient = webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {
    private val generateKey = "GAME_GENERATE_CONVERSATION_ROUND"
    private val reviewKey = "GAME_REVIEW_CONVERSATION_ROUND"

    private fun finish(user: MockedAuthenticatedUser?, gameId: UUID, duration: String = "00:02:30") =
        apiClient.finishGame(FinishConversationRoundRequest(gameId = gameId, duration = duration), user)

    private fun answerAllCorrectly(user: MockedAuthenticatedUser, gameId: UUID) = storedCards(gameId).forEach {
        check(user, gameId, it.id, it.answer).body!!.score shouldBe WordAnswerScore.CORRECT
    }

    @Nested
    @DisplayName("[POST] /start")
    inner class Start {
        @Test
        fun `200 - should mix stored cards with an AI card and hide the answers`() {
            val user = mockAuthenticatedUser()

            val round = startedRound(user)

            round.instruction.map { it.type } shouldContainExactlyInAnyOrder
                    listOf(FIX_MISTAKE, FIX_MISTAKE, FILL_GAP, FILL_GAP, SAY_IT_BETTER)
            round.instruction.take(3).map { it.type }.toSet() shouldHaveSize 3

            val fixCard = round.instruction.first { it.type == FIX_MISTAKE }
            fixCard.sentence shouldBe "Yesterday I go to the park with my sister."
            fixCard.phrase shouldBe "I go"
            fixCard.hint shouldBe null

            round.instruction.filter { it.type == FILL_GAP }.forEach { card ->
                card.sentence shouldContain "___"
                card.phrase shouldBe null
                card.hint shouldNotBe null
            }
            round.instruction.first { it.type == SAY_IT_BETTER }.sentence shouldBe "I like walking in the forest."

            storedCards(round.gameId).filter { it.type != FIX_MISTAKE }.forEach { stored ->
                val shown = round.instruction.first { it.id == stored.id }
                "${shown.sentence} ${shown.hint}" shouldNotContain stored.answer
            }
            with(ongoingGameRepository.findById(round.gameId).block()!!) {
                type shouldBe GameType.CONVERSATION_ROUND
                difficulty shouldBe GameDifficulty.MEDIUM
                userId shouldBe user.userInfo.id
            }
            countAiCalls(user.userInfo.id, generateKey) shouldBe 1
        }

        @Test
        fun `200 - should never send the expected answer in the raw response`() {
            val user = mockAuthenticatedUser()

            val raw = apiClient.post(
                url = "/api/v1/games/conversation-round/start",
                body = mapOf(
                    "conversationId" to seedConversation(user.userInfo.id),
                    "completedCardKeys" to emptyList<String>(),
                    "missedCardKeys" to emptyList<String>()
                ),
                user = user,
                responseBodyType = object : ParameterizedTypeReference<Map<String, Any>>() {}
            ).body!!

            raw.keys shouldBe setOf("gameId", "instruction")
            (raw["instruction"] as List<*>).forEach { card ->
                (card as Map<*, *>).keys shouldBe setOf("id", "key", "type", "sentence", "phrase", "hint")
            }
        }

        @Test
        fun `200 - should keep the keys stable, put missed cards first and leave completed ones out`() {
            val user = mockAuthenticatedUser()
            val conversationId = seedConversation(user.userInfo.id)
            val firstRound = startedRound(user, conversationId).instruction
            startedRound(user, conversationId).instruction.map { it.key } shouldContainExactly firstRound.map { it.key }

            val completed = firstRound.first { it.type == FIX_MISTAKE }.key
            val missed = firstRound.last().key
            val nextRound = startedRound(user, conversationId, setOf(completed), setOf(missed)).instruction

            nextRound.first().key shouldBe missed
            nextRound.map { it.key } shouldNotContain completed
            // The completed mistake is free now, so its rule can be practised in a new situation
            nextRound.map { it.type } shouldContainExactlyInAnyOrder
                    listOf(FIX_MISTAKE, FILL_GAP, FILL_GAP, SAY_IT_BETTER, SAME_RULE)
        }

        @Test
        fun `200 - should start without AI cards when the AI fails`() {
            val user = mockAuthenticatedUser()
            val conversationId = seedConversation(user.userInfo.id, userMessage = TestData.AI_FAILURE_USER_MESSAGE)

            startedRound(user, conversationId).instruction.map { it.type } shouldContainExactly
                    listOf(FIX_MISTAKE, FILL_GAP, FIX_MISTAKE, FILL_GAP)
        }

        @Test
        @StubbedAiOnly
        fun `200 - should fill up with more mistakes when the AI fails and there are no phrases`() {
            val user = mockAuthenticatedUser()
            val conversationId = seedConversation(
                userId = user.userInfo.id,
                userMessage = "${TestData.AI_FAILURE_USER_MESSAGE} She have a dog.",
                mistakes = TestData.MISTAKES + TestData.mistake(phrase = "She have", correctForm = "She has"),
                vocabularyTips = emptySet(),
                phraseTips = emptySet()
            )

            startedRound(user, conversationId).instruction.map { it.type } shouldContainExactly
                    listOf(FIX_MISTAKE, FIX_MISTAKE, FIX_MISTAKE)
        }

        @Test
        fun `400 - should reject a conversation with fewer than 3 cards without calling the AI`() {
            val user = mockAuthenticatedUser()
            val conversationId = seedConversation(
                userId = user.userInfo.id,
                mistakes = emptySet(),
                vocabularyTips = emptySet()
            )

            start(user, conversationId).status shouldBe HttpStatus.BAD_REQUEST
            assertAiProviderUsageLogNotCreated(user.userInfo.id, generateKey)
            ongoingGameRepository.findAllByUserId(user.userInfo.id).collectList().block()!!.shouldBeEmpty()
        }

        @Test
        @StubbedAiOnly
        fun `502 - should report the AI failure when there are fewer than 3 cards without the AI`() {
            val user = mockAuthenticatedUser()
            val conversationId = seedConversation(
                userId = user.userInfo.id,
                userMessage = TestData.AI_FAILURE_USER_MESSAGE,
                vocabularyTips = emptySet(),
                phraseTips = emptySet()
            )

            start(user, conversationId).status shouldBe HttpStatus.BAD_GATEWAY
            ongoingGameRepository.findAllByUserId(user.userInfo.id).collectList().block()!!.shouldBeEmpty()
        }

        @Test
        fun `400 - should reject too many card keys`() {
            val user = mockAuthenticatedUser()
            val tooManyKeys = List(1001) { "key-$it" }.toSet()

            start(user, UUID.randomUUID(), completed = tooManyKeys).status shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        fun `404 - should not find an unknown conversation or one of another user`() {
            val user = mockAuthenticatedUser()

            start(user, UUID.randomUUID()).status shouldBe HttpStatus.NOT_FOUND
            start(user, seedConversation(seedOtherUser().id!!)).status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `401 - anonymous user cannot use any of the endpoints`() {
            val id = UUID.randomUUID()

            start(null, id).status shouldBe HttpStatus.UNAUTHORIZED
            check(null, id, id, "answer").status shouldBe HttpStatus.UNAUTHORIZED
            finish(null, id).status shouldBe HttpStatus.UNAUTHORIZED
        }
    }

    @Nested
    @DisplayName("[POST] /check-answer")
    inner class CheckAnswer {
        @Test
        fun `200 - FIX_MISTAKE - should accept an exact fragment or whole sentence without the AI`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val (first, second) = storedCards(round.gameId).filter { it.type == FIX_MISTAKE }

            with(check(user, round.gameId, first.id, "  i  WENT. ").body!!) {
                cardId shouldBe first.id
                score shouldBe WordAnswerScore.CORRECT
                correctAnswer shouldBe "I went"
                feedback shouldBe null
            }
            check(user, round.gameId, second.id, "We were very happy there").body!!.score shouldBe
                    WordAnswerScore.CORRECT
            assertAiProviderUsageLogNotCreated(user.userInfo.id, reviewKey)
        }

        @Test
        fun `200 - FIX_MISTAKE - should let the AI review a different version`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val card = storedCard(round.gameId, FIX_MISTAKE)

            with(check(user, round.gameId, card.id, "I was going").body!!) {
                score shouldNotBe WordAnswerScore.INCORRECT
                feedback!!.isNotBlank() shouldBe true
            }
            countAiCalls(user.userInfo.id, reviewKey) shouldBe 1
        }

        @Test
        fun `200 - FILL_GAP - should score typing without the AI`() {
            val user = mockAuthenticatedUser()

            mapOf(
                "Break the ice" to WordAnswerScore.CORRECT,
                "break the ise" to WordAnswerScore.HALF_CORRECT,
                "brek the ice" to WordAnswerScore.HALF_CORRECT,
                "break" to WordAnswerScore.INCORRECT,
                "melt the snow" to WordAnswerScore.INCORRECT
            ).forEach { (answer, expectedScore) ->
                val round = startedRound(user)
                val card = storedCards(round.gameId).first { it.answer == "break the ice" }

                with(check(user, round.gameId, card.id, answer).body!!) {
                    score shouldBe expectedScore
                    correctAnswer shouldBe "break the ice"
                }
            }
            assertAiProviderUsageLogNotCreated(user.userInfo.id, reviewKey)
        }

        @Test
        @StubbedAiOnly
        fun `200 - SAY_IT_BETTER and SAME_RULE - should return the AI score with an example answer`() {
            val user = mockAuthenticatedUser()
            val conversationId = seedConversation(user.userInfo.id)
            val fixKey = startedRound(user, conversationId).instruction.first { it.type == FIX_MISTAKE }.key
            val round = startedRound(user, conversationId, completed = setOf(fixKey))

            listOf(
                SAY_IT_BETTER to ("stub-half-correct" to WordAnswerScore.HALF_CORRECT),
                SAME_RULE to ("stub-incorrect" to WordAnswerScore.INCORRECT)
            ).forEach { (type, expected) ->
                val card = storedCard(round.gameId, type)
                with(check(user, round.gameId, card.id, expected.first).body!!) {
                    score shouldBe expected.second
                    correctAnswer shouldBe card.answer
                    feedback!!.isNotBlank() shouldBe true
                }
            }
        }

        @Test
        fun `200 - should show the answer for a blank one without the AI`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)

            storedCards(round.gameId).forEach { card ->
                with(check(user, round.gameId, card.id, "  ").body!!) {
                    score shouldBe WordAnswerScore.INCORRECT
                    correctAnswer shouldBe card.answer
                    feedback shouldBe null
                }
            }
            assertAiProviderUsageLogNotCreated(user.userInfo.id, reviewKey)
        }

        @Test
        fun `200 - should return the first result when the card is checked again`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val card = storedCard(round.gameId, FILL_GAP)

            val first = check(user, round.gameId, card.id, "").body
            check(user, round.gameId, card.id, card.answer).body shouldBe first
        }

        @Test
        fun `200 - parallel checks of one card should pay for one review and agree on the result`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val card = storedCard(round.gameId, SAY_IT_BETTER)
            val answers = listOf("stub-incorrect", "stub-half-correct", "fine", "stub-incorrect", "fine")

            val results = inParallel(answers.size) { check(user, round.gameId, card.id, answers[it]) }

            results.map { it.status }.toSet() shouldBe setOf(HttpStatus.OK)
            results.map { it.body }.toSet() shouldHaveSize 1
            countAiCalls(user.userInfo.id, reviewKey) shouldBe 1
        }

        @Test
        fun `200 - parallel checks of different cards should keep every result`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val cards = storedCards(round.gameId)

            inParallel(cards.size) { check(user, round.gameId, cards[it].id, cards[it].answer) }

            storedCards(round.gameId).map { it.result?.score }.toSet() shouldBe setOf(WordAnswerScore.CORRECT)
        }

        @Test
        fun `200 - should take over a check that was abandoned by a killed app`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val card = storedCard(round.gameId, SAY_IT_BETTER)
            val abandoned = ConversationRoundPendingCheck(UUID.randomUUID(), Instant.now().plusSeconds(1))
            val cards = ConversationRoundProperAnswers(storedCards(round.gameId)).withCard(card.copy(check = abandoned))
            val game = ongoingGameRepository.findById(round.gameId).block()!!
            ongoingGameRepository.save(game.copy(properAnswers = ongoingGameMapper.serializeProperAnswers(cards))).block()

            check(user, round.gameId, card.id, "fine").status shouldBe HttpStatus.OK
            storedCard(round.gameId, SAY_IT_BETTER).result shouldNotBe null
        }

        @Test
        @StubbedAiOnly
        fun `502 - AI failure should store nothing, so the learner can try again at once`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val card = storedCard(round.gameId, SAY_IT_BETTER)

            check(user, round.gameId, card.id, "stub-ai-failure").status shouldBe HttpStatus.BAD_GATEWAY
            with(storedCard(round.gameId, SAY_IT_BETTER)) {
                result shouldBe null
                check shouldBe null
            }

            check(user, round.gameId, card.id, "A better {{answer}} version").body!!.score shouldBe
                    WordAnswerScore.CORRECT
        }

        @Test
        fun `404 - should not find another user's game, an unknown card or a finished game`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val card = round.instruction.first()

            check(mockAuthenticatedUser(), round.gameId, card.id, "x").status shouldBe HttpStatus.NOT_FOUND
            check(user, round.gameId, UUID.randomUUID(), "x").status shouldBe HttpStatus.NOT_FOUND
            finish(user, round.gameId).status shouldBe HttpStatus.OK
            check(user, round.gameId, card.id, "x").status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `400 - should reject a too long answer`() {
            val user = mockAuthenticatedUser()

            check(user, UUID.randomUUID(), UUID.randomUUID(), "x".repeat(1001)).status shouldBe HttpStatus.BAD_REQUEST
        }
    }

    @Nested
    @DisplayName("[POST] /finish and /cancel")
    inner class Finish {
        @Test
        fun `200 - a perfect round should earn the maximum score and XP`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            answerAllCorrectly(user, round.gameId)

            with(finish(user, round.gameId).body!!) {
                score shouldBe GamesConfig.GameScoring.MaxScore.CONVERSATION_ROUND
                maxScore shouldBe 500
                grade shouldBe GameGrade.S
                reviewedAnswers.map { it.cardId } shouldContainExactly round.instruction.map { it.id }
                reviewedAnswers.map { it.key } shouldContainExactly round.instruction.map { it.key }
            }
            progressRepository.assertGameCompletedEvent(
                userId = user.userInfo.id,
                language = LanguageName.ENGLISH,
                difficulty = GameDifficulty.MEDIUM,
                flawless = true
            )
            ongoingGameRepository.findById(round.gameId).block() shouldBe null
        }

        @Test
        fun `200 - unanswered cards should count as incorrect`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            val answered = storedCard(round.gameId, FILL_GAP)
            check(user, round.gameId, answered.id, answered.answer)

            with(finish(user, round.gameId).body!!) {
                score shouldBe 100
                grade shouldBe GameGrade.D
                reviewedAnswers.filter { it.score == WordAnswerScore.CORRECT }.map { it.cardId } shouldBe
                        listOf(answered.id)
                reviewedAnswers.count { it.score == WordAnswerScore.INCORRECT } shouldBe 4
            }
        }

        @Test
        fun `200 - a round without any correct answer should earn no XP`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            check(user, round.gameId, round.instruction.first().id, "")

            finish(user, round.gameId).body!!.score shouldBe 0

            progressRepository.feedOf(user.userInfo.id, LanguageName.ENGLISH).sumOf { it.xp } shouldBe 0
        }

        @Test
        fun `200 - should finish a round without gap cards`() {
            val user = mockAuthenticatedUser()
            val conversationId = seedConversation(
                userId = user.userInfo.id,
                vocabularyTips = emptySet(),
                phraseTips = emptySet()
            )
            val round = startedRound(user, conversationId)
            round.instruction.none { it.type == FILL_GAP } shouldBe true
            answerAllCorrectly(user, round.gameId)

            val response = finish(user, round.gameId)

            response.status shouldBe HttpStatus.OK
            response.body!!.score shouldBe GamesConfig.GameScoring.MaxScore.CONVERSATION_ROUND
            response.body.reviewedAnswers shouldHaveSize round.instruction.size
        }

        @Test
        fun `200 - gap results should update the mastery of words in the vocabulary`() {
            val user = mockAuthenticatedUser()
            val word = wordRepository.save(
                wordFactory.mockEntity(
                    sourceWord = "unwind",
                    language = LanguageName.ENGLISH,
                    userId = user.userInfo.id
                )
            ).block()!!
            wordProgressRepository.save(
                wordProgressFactory.mockEntity(wordId = word.id!!, userId = user.userInfo.id)
            ).block()
            val round = startedRound(user)
            answerAllCorrectly(user, round.gameId)

            finish(user, round.gameId)

            wordProgressRepository.findAllByUserId(user.userInfo.id).collectList().block()!!.single()
                .correctCount shouldBe 1
        }

        @Test
        fun `200 - parallel finishes should pay out only once`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            answerAllCorrectly(user, round.gameId)

            val statuses = inParallel(4) { finish(user, round.gameId).status }

            statuses shouldContainExactlyInAnyOrder listOf(HttpStatus.OK) + List(3) { HttpStatus.NOT_FOUND }
            finishedGameRepository.findAllByUserId(user.userInfo.id).collectList().block()!! shouldHaveSize 1
            progressRepository.assertGameCompletedEvent(user.userInfo.id, LanguageName.ENGLISH, GameDifficulty.MEDIUM)
        }

        @Test
        fun `200 - finish racing with check-answer should count every result returned to the learner`() {
            val user = mockAuthenticatedUser()

            repeat(5) {
                val round = startedRound(user)
                val cards = storedCards(round.gameId)

                val responses = inParallel(cards.size + 1) { index ->
                    if (index < cards.size) {
                        check(user, round.gameId, cards[index].id, cards[index].answer) to null
                    } else {
                        null to finish(user, round.gameId)
                    }
                }

                val checks = responses.mapNotNull { it.first }
                checks.map { it.status }.filterNot { it == HttpStatus.OK || it == HttpStatus.NOT_FOUND }.shouldBeEmpty()
                val confirmedCards = checks.filter { it.status == HttpStatus.OK }.map { it.body!!.cardId }
                responses.last().second!!.body!!.reviewedAnswers
                    .filter { it.score == WordAnswerScore.CORRECT }
                    .map { it.cardId } shouldContainExactlyInAnyOrder confirmedCards
            }
        }

        @Test
        fun `400 and 404 - should reject a wrong duration and another user's game`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)

            finish(user, round.gameId, duration = "2 minutes").status shouldBe HttpStatus.BAD_REQUEST
            finish(mockAuthenticatedUser(), round.gameId).status shouldBe HttpStatus.NOT_FOUND
            ongoingGameRepository.findById(round.gameId).block() shouldNotBe null
        }

        @Test
        fun `204 - should cancel a round without XP`() {
            val user = mockAuthenticatedUser()
            val round = startedRound(user)
            answerAllCorrectly(user, round.gameId)

            apiClient.cancelGame(round.gameId, mockAuthenticatedUser()).status shouldBe HttpStatus.NOT_FOUND
            apiClient.cancelGame(round.gameId, user).status shouldBe HttpStatus.NO_CONTENT

            finishedGameRepository.findAllByUserId(user.userInfo.id).collectList().block()!!.single()
                .result shouldBe GameResult.CANCELLED
            progressRepository.feedOf(user.userInfo.id, LanguageName.ENGLISH).shouldBeEmpty()
            finish(user, round.gameId).status shouldBe HttpStatus.NOT_FOUND
        }
    }
}
