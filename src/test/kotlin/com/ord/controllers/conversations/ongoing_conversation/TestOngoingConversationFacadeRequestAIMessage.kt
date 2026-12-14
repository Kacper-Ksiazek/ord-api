package com.ord.controllers.conversations.ongoing_conversation

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.features.conversation.api.requests.CreateAIConversationMessageRequest
import com.ord.features.conversation.models.conversation_message.enums.ConversationMessageSender
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotBeBlank
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.http.HttpStatus
import org.springframework.r2dbc.core.DatabaseClient
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID

@DisplayName("- OngoingConversationController [POST] /api/v1/conversations/ongoing/ai/request-message - request AI response")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
class TestOngoingConversationFacadeRequestAIMessage @Autowired constructor(
    conversationRepository: ConversationRepository,
    conversationMessageRepository: ConversationMessageRepository,
    databaseClient: DatabaseClient,
    webClient: WebTestClient,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : OngoingConversationTestBase(
    conversationRepository = conversationRepository,
    conversationMessageRepository = conversationMessageRepository,
    databaseClient = databaseClient,
    webClient = webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {

    @Nested
    @DisplayName("Positive")
    inner class Positive {
        @Test
        fun `200 - should generate AI response to user message`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val request = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 2,
                latestUserMessage = TestData.USER_MESSAGE
            )

            val response = ongoingConversationAPIClient.requestAIMessage(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null
            response.body!!.shouldNotBeBlank()

            assertAiProviderUsageLogCreated(authenticatedUser.userInfo.id, "CONVERSATION_AI_RESPONSE")
        }

        @Test
        fun `200 - AI message should be persisted`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.C1)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val request = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 2,
                latestUserMessage = TestData.USER_MESSAGE
            )

            ongoingConversationAPIClient.requestAIMessage(
                body = request,
                user = authenticatedUser
            )

            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            // Only AI message should be saved (user message is NOT saved by /request-ai-message)
            updatedConversation.messages shouldHaveSize 2
            updatedConversation.messages[0].sender shouldBe ConversationMessageSender.AI
            updatedConversation.messages[1].sender shouldBe ConversationMessageSender.AI
            updatedConversation.messages[1].messageOrder shouldBe 2
            updatedConversation.messages[1].content.shouldNotBeBlank()
        }
    }

    @Nested
    @DisplayName("Negative")
    inner class Negative {
        @Test
        fun `401 - anonymous user cannot request AI message`() {
            val request = CreateAIConversationMessageRequest(
                conversationId = UUID.randomUUID(),
                messageOrder = 2,
                latestUserMessage = TestData.USER_MESSAGE
            )

            val response = ongoingConversationAPIClient.requestAIMessage(
                body = request,
                user = null
            )

            response.status shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        fun `404 - cannot request AI message for non-existent conversation`() {
            val authenticatedUser = mockAuthenticatedUser()

            val request = CreateAIConversationMessageRequest(
                conversationId = UUID.randomUUID(),
                messageOrder = 2,
                latestUserMessage = TestData.USER_MESSAGE
            )

            val response = ongoingConversationAPIClient.requestAIMessage(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `404 - user cannot request AI message for another user's conversation`() {
            val owner = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )
            val otherUser = mockAuthenticatedUser()

            val conversation = createConversation(owner)

            seedOpeningAIMessage(conversation.id)

            val request = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 2,
                latestUserMessage = TestData.USER_MESSAGE
            )

            val response = ongoingConversationAPIClient.requestAIMessage(
                body = request,
                user = otherUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }
    }
}
