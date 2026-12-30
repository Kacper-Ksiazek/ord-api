package com.ord.features.game.variants.conversation_round.services

import com.ord.features.game.model.ongoing_game.OngoingConversationRoundGameDTO
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.dto.api_requests.CheckConversationRoundAnswerRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.FinishConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.StartConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_responses.FinishedConversationRoundResponse
import reactor.core.publisher.Mono
import java.util.UUID

interface ConversationRoundGameService {
    fun startRound(userId: UUID, body: StartConversationRoundRequest): Mono<OngoingConversationRoundGameDTO>

    /**
     * Returns the card with its final result. The first check decides: a repeated one returns the stored result, and
     * one sent while the first is still being reviewed waits for it instead of paying for a second review.
     */
    fun checkAnswer(userId: UUID, body: CheckConversationRoundAnswerRequest): Mono<ConversationRoundStoredCard>

    fun finishRound(userId: UUID, body: FinishConversationRoundRequest): Mono<FinishedConversationRoundResponse>
}
