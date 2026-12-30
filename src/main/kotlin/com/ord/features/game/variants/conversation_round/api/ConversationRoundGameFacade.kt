package com.ord.features.game.variants.conversation_round.api

import com.ord.features.game.variants.conversation_round.dto.api_requests.CheckConversationRoundAnswerRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.FinishConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.StartConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_responses.CheckedConversationRoundAnswerResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.FinishedConversationRoundResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.StartedConversationRoundResponse
import org.springframework.http.ResponseEntity
import reactor.core.publisher.Mono
import java.util.UUID

interface ConversationRoundGameFacade {
    fun startGame(
        userId: UUID,
        body: StartConversationRoundRequest
    ): Mono<ResponseEntity<StartedConversationRoundResponse>>

    fun checkAnswer(
        userId: UUID,
        body: CheckConversationRoundAnswerRequest
    ): Mono<ResponseEntity<CheckedConversationRoundAnswerResponse>>

    fun finishGame(
        userId: UUID,
        body: FinishConversationRoundRequest
    ): Mono<ResponseEntity<FinishedConversationRoundResponse>>
}
