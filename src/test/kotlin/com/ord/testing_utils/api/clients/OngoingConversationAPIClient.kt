package com.ord.testing_utils.api.clients

import com.ord.features.conversation.api.facades.helpers.ai_responses.AIMessageLearningTips
import com.ord.features.conversation.api.facades.helpers.ai_responses.ConversationUserMessageAnalysisPayload
import com.ord.features.conversation.api.facades.helpers.ai_responses.ReviewedPracticeAnswer
import com.ord.features.conversation.api.facades.helpers.ai_responses.SuggestedConversationReplies
import com.ord.features.conversation.api.facades.helpers.ai_responses.UsedPhrases
import com.ord.features.conversation.api.requests.CreateAIConversationMessageRequest
import com.ord.features.conversation.api.requests.FindUsedPhrasesRequest
import com.ord.features.conversation.api.requests.GetAnalysisForUserConversationMessageRequest
import com.ord.features.conversation.api.requests.GetLearningTipsForAIMessageRequest
import com.ord.features.conversation.api.requests.ReviewPracticeAnswerRequest
import com.ord.features.conversation.api.requests.SaveUserConversationMessageRequest
import com.ord.features.conversation.api.requests.SuggestConversationRepliesRequest
import com.ord.features.conversation.models.conversation_message.ConversationMessageDTO
import com.ord.testing_utils.api.APITestClient
import com.ord.testing_utils.api.dto.APIClientResponse
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpStatus
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.*

class OngoingConversationAPIClient(
    webClient: WebTestClient
) : APITestClient(webClient) {
    val baseUrl = "/api/v1/conversations/ongoing"
    private val conversationAPIClient = ConversationAPIClient(webClient)

    /**
     * The app saves a streamed AI message fire-and-forget after the stream completes, so a request sent right
     * after the response can still miss it (more likely under parallel test load). Polls until the message with
     * [messageOrder] is visible, for up to ~10 s; it never fails itself — the test's own assertions decide.
     */
    private fun awaitAIMessagePersisted(conversationId: UUID, messageOrder: Int, user: MockedAuthenticatedUser) {
        repeat(100) {
            val messages = conversationAPIClient.getConversationById(conversationId, user).body?.messages.orEmpty()
            if (messages.any { it.messageOrder == messageOrder }) return
            Thread.sleep(100)
        }
    }

    fun initializeConversationByAI(
        conversationId: UUID,
        user: MockedAuthenticatedUser? = null
    ): APIClientResponse<String?> {
        return post(
            url = "$baseUrl/ai/initialize?conversationId=$conversationId",
            body = null,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<String>() {}
        ).also { response ->
            if (user != null && response.status == HttpStatus.OK) {
                awaitAIMessagePersisted(conversationId, messageOrder = 0, user = user)
            }
        }
    }

    fun requestAIMessage(
        body: CreateAIConversationMessageRequest,
        user: MockedAuthenticatedUser? = null
    ): APIClientResponse<String?> {
        return post(
            url = "$baseUrl/ai/request-message",
            body = body,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<String>() {}
        ).also { response ->
            if (user != null && response.status == HttpStatus.OK) {
                awaitAIMessagePersisted(body.conversationId, messageOrder = body.messageOrder, user = user)
            }
        }
    }

    fun saveUserMessage(
        body: SaveUserConversationMessageRequest,
        user: MockedAuthenticatedUser? = null
    ): APIClientResponse<ConversationMessageDTO?> {
        return post(
            url = "$baseUrl/user/save-message",
            body = body,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<ConversationMessageDTO>() {}
        )
    }

    fun generateAnalysis(
        body: GetAnalysisForUserConversationMessageRequest,
        user: MockedAuthenticatedUser? = null
    ): APIClientResponse<ConversationUserMessageAnalysisPayload?> {
        return post(
            url = "$baseUrl/user/generate-analysis",
            body = body,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<ConversationUserMessageAnalysisPayload>() {}
        )
    }

    fun generateLearningTips(
        body: GetLearningTipsForAIMessageRequest,
        user: MockedAuthenticatedUser? = null
    ): APIClientResponse<AIMessageLearningTips?> {
        return post(
            url = "$baseUrl/ai/generate-learning-tips",
            body = body,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<AIMessageLearningTips>() {}
        )
    }

    fun suggestReplies(
        body: SuggestConversationRepliesRequest,
        user: MockedAuthenticatedUser? = null
    ): APIClientResponse<SuggestedConversationReplies?> {
        return post(
            url = "$baseUrl/user/suggest-replies",
            body = body,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<SuggestedConversationReplies>() {}
        )
    }

    fun reviewPracticeAnswer(
        body: ReviewPracticeAnswerRequest,
        user: MockedAuthenticatedUser? = null
    ): APIClientResponse<ReviewedPracticeAnswer?> {
        return post(
            url = "$baseUrl/user/review-practice-answer",
            body = body,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<ReviewedPracticeAnswer>() {}
        )
    }

    fun findUsedPhrases(
        body: FindUsedPhrasesRequest,
        user: MockedAuthenticatedUser? = null
    ): APIClientResponse<UsedPhrases?> {
        return post(
            url = "$baseUrl/user/find-used-phrases",
            body = body,
            user = user,
            responseBodyType = object : ParameterizedTypeReference<UsedPhrases>() {}
        )
    }
}
