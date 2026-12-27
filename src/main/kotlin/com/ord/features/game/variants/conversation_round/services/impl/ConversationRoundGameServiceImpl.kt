package com.ord.features.game.variants.conversation_round.services.impl

import com.ord.config.GamesConfig
import com.ord.config.GamesConfig.ConversationRound
import com.ord.exceptions.REST.BadRequestException
import com.ord.exceptions.REST.NotFoundException
import com.ord.features.conversation.services.ConversationService
import com.ord.features.game.model.ongoing_game.OngoingConversationRoundGameDTO
import com.ord.features.game.model.ongoing_game.OngoingGameEntity
import com.ord.features.game.model.ongoing_game.OngoingGameMapper
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameType
import com.ord.features.game.model.ongoing_game.json.ConversationRoundPendingCheck
import com.ord.features.game.model.ongoing_game.json.ConversationRoundProperAnswers
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.services.GameReviewService
import com.ord.features.game.services.OngoingGameService
import com.ord.features.game.variants.conversation_round.ai.ConversationRoundAIGenerateService
import com.ord.features.game.variants.conversation_round.ai.ConversationRoundAIReviewService
import com.ord.features.game.variants.conversation_round.cards.ConversationRoundMaterial
import com.ord.features.game.variants.conversation_round.cards.ConversationRoundPlan
import com.ord.features.game.variants.conversation_round.cards.reviewWithoutAI
import com.ord.features.game.variants.conversation_round.dto.api_requests.CheckConversationRoundAnswerRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.FinishConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.StartConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_responses.FinishedConversationRoundResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.ReviewedConversationRoundCard
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import com.ord.features.game.variants.conversation_round.services.ConversationRoundGameService
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import com.ord.shared.utils.data_classes.Percentage
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.time.Instant
import java.util.UUID

@Service
class ConversationRoundGameServiceImpl(
    private val conversationService: ConversationService,
    private val ongoingGameService: OngoingGameService,
    private val ongoingGameMapper: OngoingGameMapper,
    private val gameReviewService: GameReviewService,
    private val aiGenerateService: ConversationRoundAIGenerateService,
    private val aiReviewService: ConversationRoundAIReviewService,
) : ConversationRoundGameService {
    private val logger = LoggerFactory.getLogger(ConversationRoundGameServiceImpl::class.java)

    override fun startRound(
        userId: UUID,
        body: StartConversationRoundRequest
    ): Mono<OngoingConversationRoundGameDTO> {
        return conversationService
            .findByIdOrFailWithMessages(id = body.conversationId, userId = userId)
            .flatMap { conversation ->
                val plan = ConversationRoundPlan(
                    material = ConversationRoundMaterial(conversation),
                    completedCardKeys = body.completedCardKeys,
                    missedCardKeys = body.missedCardKeys
                )
                if (!plan.canReachMinimum) return@flatMap notEnoughCards()

                aiGenerateService
                    .generate(
                        userId = userId,
                        conversation = conversation,
                        mistakes = plan.sameRuleMistakes,
                        sentences = plan.plainSentences
                    )
                    .map { aiCards -> plan.complete(aiCards) }
                    .onErrorResume { error ->
                        val storedCards = plan.complete(emptyList())
                        // Too short only because of the AI: the learner should see its error and try again
                        if (storedCards.size < ConversationRound.MIN_CARDS) return@onErrorResume Mono.error(error)

                        logger.warn("Conversation round starts without AI cards: {}", error.message)
                        Mono.just(storedCards)
                    }
                    .flatMap { cards ->
                        if (cards.size < ConversationRound.MIN_CARDS) return@flatMap notEnoughCards()

                        ongoingGameService.save(
                            OngoingGameEntity(
                                userId = userId,
                                type = GameType.CONVERSATION_ROUND,
                                language = conversation.language,
                                difficulty = GameDifficulty.MEDIUM,
                                properAnswers = ongoingGameMapper.serializeProperAnswers(
                                    ConversationRoundProperAnswers(cards)
                                )
                            )
                        )
                    }
            }
            .map { ongoingGameMapper.toConversationRoundDTO(it) }
    }

    override fun checkAnswer(
        userId: UUID,
        body: CheckConversationRoundAnswerRequest
    ): Mono<ConversationRoundStoredCard> {
        val token = UUID.randomUUID()

        return updateCard(gameId = body.gameId, cardId = body.cardId, userId = userId) { card ->
            val now = Instant.now()

            when {
                card.result != null -> card
                card.check != null && card.check.expiresAt > now -> card
                else -> card.reviewWithoutAI(body.answer)
                    ?.let { card.copy(result = it, check = null) }
                    ?: card.copy(
                        check = ConversationRoundPendingCheck(token, now + ConversationRound.CHECK_RESERVATION)
                    )
            }
        }.flatMap { game ->
            val card = game.properAnswers.card(body.cardId)!!

            when {
                card.result != null -> Mono.just(card)
                card.check?.token == token -> reviewWithAI(game, card, body.answer, token)
                else -> Mono.delay(ConversationRound.CHECK_POLL_INTERVAL)
                    .then(Mono.defer { checkAnswer(userId, body) })
            }
        }
    }

    override fun finishRound(
        userId: UUID,
        body: FinishConversationRoundRequest
    ): Mono<FinishedConversationRoundResponse> {
        // The lock makes the score include every result that a parallel check has already returned to the learner
        return ongoingGameService.lockAndRun(body.gameId, userId) { entity ->
            val game = entity.toRoundOrFail()
            val reviewedCards = game.properAnswers.cards.map { card ->
                ReviewedConversationRoundCard(
                    cardId = card.id,
                    key = card.key,
                    type = card.type,
                    score = card.result?.score ?: WordAnswerScore.INCORRECT
                )
            }
            val maxScore = GamesConfig.GameScoring.MaxScore.CONVERSATION_ROUND
            val score = GameReviewService.calculatedWeightedModuleScore(
                earnedPoints = reviewedCards.sumOf { it.score.wage },
                pointsToEarn = reviewedCards.size * WordAnswerScore.CORRECT.wage,
                moduleWeight = Percentage(100),
                gameMaxScore = maxScore
            )

            ongoingGameService.claimAndRun(game) {
                gameReviewService
                    .updateDBPointsForManyWords(
                        userId = userId,
                        language = game.language,
                        ratedWords = game.properAnswers.cards
                            .filter { it.type == ConversationRoundCardType.FILL_GAP }
                            .associate { it.answer to (it.result?.score ?: WordAnswerScore.INCORRECT) }
                    )
                    .then(Mono.defer {
                        ongoingGameService.completeGame(ongoingGame = game, score = score, duration = body.duration)
                    })
                    .thenReturn(
                        FinishedConversationRoundResponse(
                            score = score,
                            maxScore = maxScore,
                            reviewedAnswers = reviewedCards
                        )
                    )
            }
        }
    }

    /** Runs outside any transaction. The reservation is given back when the review fails or the client disconnects. */
    private fun reviewWithAI(
        game: OngoingConversationRoundGameDTO,
        card: ConversationRoundStoredCard,
        answer: String,
        token: UUID
    ): Mono<ConversationRoundStoredCard> {
        val release = Mono.defer {
            updateCard(gameId = game.id, cardId = card.id, userId = game.userId) {
                if (it.check?.token == token) it.copy(check = null) else it
            }
        }.onErrorComplete()

        return Mono.usingWhen(
            Mono.just(card),
            {
                aiReviewService
                    .review(userId = game.userId, language = game.language, card = card, answer = answer)
                    .flatMap { result ->
                        updateCard(gameId = game.id, cardId = card.id, userId = game.userId) {
                            if (it.result != null) it else it.copy(result = result, check = null)
                        }
                    }
                    .map { it.properAnswers.card(card.id)!! }
            },
            { Mono.empty<Unit>() },
            { _, _ -> release },
            { release }
        )
    }

    /** Changes one card under a row lock, so parallel checks of the same round never overwrite each other. */
    private fun updateCard(
        gameId: UUID,
        cardId: UUID,
        userId: UUID,
        change: (ConversationRoundStoredCard) -> ConversationRoundStoredCard
    ): Mono<OngoingConversationRoundGameDTO> {
        return ongoingGameService.lockAndRun(gameId, userId) { entity ->
            val game = entity.toRoundOrFail()
            val card = game.properAnswers.card(cardId)
                ?: return@lockAndRun Mono.error(NotFoundException("Card $cardId not found"))
            val changedCard = change(card)

            if (changedCard == card) return@lockAndRun Mono.just(game)

            val changedGame = game.copy(properAnswers = game.properAnswers.withCard(changedCard))
            ongoingGameService.save(ongoingGameMapper.toEntity(changedGame)).thenReturn(changedGame)
        }
    }

    private fun OngoingGameEntity.toRoundOrFail(): OngoingConversationRoundGameDTO {
        if (type != GameType.CONVERSATION_ROUND) throw NotFoundException("Conversation round $id not found")

        return ongoingGameMapper.toConversationRoundDTO(this)
    }

    private fun <T : Any> notEnoughCards(): Mono<T> =
        Mono.error(BadRequestException("This conversation does not have enough material for a round"))
}
