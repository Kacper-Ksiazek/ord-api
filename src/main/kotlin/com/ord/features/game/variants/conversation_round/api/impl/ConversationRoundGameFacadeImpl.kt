package com.ord.features.game.variants.conversation_round.api.impl

import com.ord.features.game.variants.conversation_round.api.ConversationRoundGameFacade
import com.ord.features.game.variants.conversation_round.dto.api_requests.CheckConversationRoundAnswerRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.FinishConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.StartConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_responses.CheckedConversationRoundAnswerResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.FinishedConversationRoundResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.StartedConversationRoundResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.toConversationRoundCard
import com.ord.features.game.variants.conversation_round.services.ConversationRoundGameService
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.util.UUID

@Service
class ConversationRoundGameFacadeImpl(
    private val conversationRoundGameService: ConversationRoundGameService,
) : ConversationRoundGameFacade {
    override fun startGame(
        userId: UUID,
        body: StartConversationRoundRequest
    ): Mono<ResponseEntity<StartedConversationRoundResponse>> {
        return conversationRoundGameService
            .startRound(userId, body)
            .map { game ->
                ResponseEntity.ok(
                    StartedConversationRoundResponse(
                        gameId = game.id,
                        instruction = game.properAnswers.cards.map { it.toConversationRoundCard() }
                    )
                )
            }
    }

    override fun checkAnswer(
        userId: UUID,
        body: CheckConversationRoundAnswerRequest
    ): Mono<ResponseEntity<CheckedConversationRoundAnswerResponse>> {
        return conversationRoundGameService
            .checkAnswer(userId, body)
            .map { card ->
                val result = card.result ?: error("A checked card must have a result")

                ResponseEntity.ok(
                    CheckedConversationRoundAnswerResponse(
                        cardId = card.id,
                        score = result.score,
                        correctAnswer = card.answer,
                        feedback = result.feedback
                    )
                )
            }
    }

    override fun finishGame(
        userId: UUID,
        body: FinishConversationRoundRequest
    ): Mono<ResponseEntity<FinishedConversationRoundResponse>> {
        return conversationRoundGameService
            .finishRound(userId, body)
            .map { ResponseEntity.ok(it) }
    }
}
