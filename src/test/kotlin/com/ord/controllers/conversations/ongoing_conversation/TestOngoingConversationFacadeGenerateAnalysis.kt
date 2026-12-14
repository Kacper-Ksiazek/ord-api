package com.ord.controllers.conversations.ongoing_conversation

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.features.conversation.api.requests.GetAnalysisForUserConversationMessageRequest
import com.ord.features.conversation.models.conversation_message.ConversationUserMessageDTO
import com.ord.features.conversation.models.conversation_message.enums.ConversationMessageSender
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeInRange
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

@DisplayName("- OngoingConversationController [POST] /api/v1/conversations/ongoing/user/generate-analysis - generate analysis for user message")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
class TestOngoingConversationFacadeGenerateAnalysis @Autowired constructor(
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
        fun `200 - should generate analysis for user message`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val messageId =
                saveUserMessage(
                    conversationId = conversation.id,
                    content = TestData.USER_MESSAGE,
                    messageOrder = 1
                )

            val response = ongoingConversationAPIClient.generateAnalysis(
                user = authenticatedUser,
                body = GetAnalysisForUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = messageId,
                    messageOrder = 1,
                    latestAIMessage = TestData.AI_MESSAGE
                )
            )

            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null
            response.body!!.grammar shouldBeInRange 0..10
            response.body.vocabulary shouldBeInRange 0..10

            assertAiProviderUsageLogCreated(authenticatedUser.userInfo.id, "CONVERSATION_REVIEW_USER_MESSAGE")
        }

        @Test
        fun `200 - should provide analysis scores`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.A2)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val userMessage = "I went shopping yesterday and bought some clothes."
            val messageId = saveUserMessage(
                conversationId = conversation.id,
                content = userMessage,
                messageOrder = 1
            )

            val request = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = messageId,
                messageOrder = 1,
                latestAIMessage = TestData.AI_MESSAGE
            )

            val response = ongoingConversationAPIClient.generateAnalysis(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null

            val analysis = response.body!!
            analysis.grammar shouldBeInRange 0..10
            analysis.vocabulary shouldBeInRange 0..10
            analysis.naturalness shouldBeInRange 0..10
            analysis.coherenceWithContext shouldBeInRange 0..10

            if (System.getProperty("INTEGRATION_TESTS") != "true") {
                analysis.tutorComment.shouldNotBeBlank()
                analysis.grammar shouldBeGreaterThan 0
                analysis.vocabulary shouldBeGreaterThan 0
                analysis.strengths.shouldNotBeEmpty()
                analysis.suggestions.shouldNotBeEmpty()
            }
        }

        @Test
        fun `200 - analysis should be persisted and linked to user message`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.C1)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val messageId = saveUserMessage(
                conversationId = conversation.id,
                content = TestData.USER_MESSAGE,
                messageOrder = 1
            )

            val request = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = messageId,
                messageOrder = 1,
                latestAIMessage = TestData.AI_MESSAGE
            )

            ongoingConversationAPIClient.generateAnalysis(
                body = request,
                user = authenticatedUser
            )

            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            updatedConversation.messages shouldHaveSize 2
            updatedConversation.messages[1].sender shouldBe ConversationMessageSender.USER
            updatedConversation.messages[1].messageOrder shouldBe 1
            updatedConversation.messages[1].content shouldBe TestData.USER_MESSAGE
            (updatedConversation.messages[1] as ConversationUserMessageDTO).analysis shouldNotBe null
            (updatedConversation.messages[1] as ConversationUserMessageDTO).analysis!!.grammar shouldBeInRange 0..10
        }

        @Test
        fun `200 - should work without latest AI message`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B1)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val messageId = saveUserMessage(
                conversationId = conversation.id,
                content = TestData.USER_MESSAGE,
                messageOrder = 1
            )

            val request = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = messageId,
                messageOrder = 1,
                latestAIMessage = null
            )

            val response = ongoingConversationAPIClient.generateAnalysis(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null
        }

        @Test
        fun `200 - should handle multiple user messages`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val message1 = "I like sports."
            val messageId1 = saveUserMessage(
                conversationId = conversation.id,
                content = message1,
                messageOrder = 1
            )

            val message2 = "My favorite is tennis."
            val messageId2 = saveUserMessage(
                conversationId = conversation.id,
                content = message2,
                messageOrder = 3
            )

            val request1 = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = messageId1,
                messageOrder = 1,
                latestAIMessage = TestData.AI_MESSAGE
            )

            val request2 = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = messageId2,
                messageOrder = 3,
                latestAIMessage = "What kind of sports do you enjoy?"
            )

            val response1 = ongoingConversationAPIClient.generateAnalysis(
                body = request1,
                user = authenticatedUser
            )

            val response2 = ongoingConversationAPIClient.generateAnalysis(
                body = request2,
                user = authenticatedUser
            )

            response1.status shouldBe HttpStatus.OK
            response2.status shouldBe HttpStatus.OK

            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            updatedConversation.messages.filter { it.sender == ConversationMessageSender.USER } shouldHaveSize 2
        }
    }

    @Nested
    @DisplayName("Negative")
    inner class Negative {
        @Test
        fun `401 - anonymous user cannot generate analysis`() {
            val request = GetAnalysisForUserConversationMessageRequest(
                conversationId = UUID.randomUUID(),
                messageId = UUID.randomUUID(),
                messageOrder = 1,
                latestAIMessage = TestData.AI_MESSAGE
            )

            val response = ongoingConversationAPIClient.generateAnalysis(
                body = request,
                user = null
            )

            response.status shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        fun `404 - cannot generate analysis for non-existent conversation`() {
            val authenticatedUser = mockAuthenticatedUser()

            val request = GetAnalysisForUserConversationMessageRequest(
                conversationId = UUID.randomUUID(),
                messageId = UUID.randomUUID(),
                messageOrder = 1,
                latestAIMessage = TestData.AI_MESSAGE
            )

            val response = ongoingConversationAPIClient.generateAnalysis(
                body = request,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `404 - user cannot generate analysis for another user's conversation`() {
            val owner = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )
            val otherUser = mockAuthenticatedUser()

            val conversation = createConversation(owner)

            seedOpeningAIMessage(conversation.id)

            // Owner saves a message
            val messageId = saveUserMessage(
                conversationId = conversation.id,
                content = TestData.USER_MESSAGE,
                messageOrder = 1
            )

            // Other user tries to generate feedback for owner's message
            val request = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = messageId,
                messageOrder = 1,
                latestAIMessage = TestData.AI_MESSAGE
            )

            val response = ongoingConversationAPIClient.generateAnalysis(
                body = request,
                user = otherUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }
    }
}
