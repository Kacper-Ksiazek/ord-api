package com.ord.testing_utils.api.clients.games

import com.ord.features.game.variants.conversation_round.dto.api_requests.CheckConversationRoundAnswerRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.FinishConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.StartConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_responses.CheckedConversationRoundAnswerResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.FinishedConversationRoundResponse
import com.ord.features.game.variants.conversation_round.dto.api_responses.StartedConversationRoundResponse
import com.ord.testing_utils.api.clients.games.bases.GameAPIClient
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import org.springframework.core.ParameterizedTypeReference
import org.springframework.test.web.reactive.server.WebTestClient

class ConversationRoundGameAPIClient(
    webClient: WebTestClient
) : GameAPIClient<
        StartedConversationRoundResponse,
        FinishConversationRoundRequest,
        FinishedConversationRoundResponse
        >(
    webClient,
    gameSlugName = "conversation-round",
    finishedGameTypeReference = object : ParameterizedTypeReference<FinishedConversationRoundResponse>() {},
    startedGameTypeReference = object : ParameterizedTypeReference<StartedConversationRoundResponse>() {}
) {
    fun startRound(
        body: StartConversationRoundRequest,
        user: MockedAuthenticatedUser? = null
    ) = post(
        url = "$baseUrl/start",
        body = body,
        user = user,
        responseBodyType = object : ParameterizedTypeReference<StartedConversationRoundResponse>() {}
    )

    fun checkAnswer(
        body: CheckConversationRoundAnswerRequest,
        user: MockedAuthenticatedUser? = null
    ) = post(
        url = "$baseUrl/check-answer",
        body = body,
        user = user,
        responseBodyType = object : ParameterizedTypeReference<CheckedConversationRoundAnswerResponse>() {}
    )
}
