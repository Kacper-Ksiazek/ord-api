package com.ord.controllers.conversations.ongoing_conversation

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.features.conversation.api.requests.SaveUserConversationMessageRequest
import com.ord.features.conversation.models.conversation_message.enums.ConversationMessageSender
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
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

@DisplayName("- OngoingConversationController [POST] /api/v1/conversations/ongoing/user/save-message - save user message")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
class TestOngoingConversationFacadeSaveUserMessage @Autowired constructor(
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
        fun `200 - should save user message and return DTO`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)
            val messageId = UUID.randomUUID()
            val messageContent = "This is my first message."

            val response = ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = messageId,
                    content = messageContent,
                    messageOrder = 1
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null
            response.body!!.id shouldBe messageId
            response.body.content shouldBe messageContent
            response.body.messageOrder shouldBe 1
            response.body.sender shouldBe ConversationMessageSender.USER
        }

        @Test
        fun `200 - saved message should be persisted in database`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.C1)
            )

            val conversation = createConversation(authenticatedUser)
            val messageId = UUID.randomUUID()
            val messageContent = "Hello, how are you?"

            ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = messageId,
                    content = messageContent,
                    messageOrder = 0
                ),
                user = authenticatedUser
            )

            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            updatedConversation.messages shouldHaveSize 1
            updatedConversation.messages[0].id shouldBe messageId
            updatedConversation.messages[0].content shouldBe messageContent
            updatedConversation.messages[0].sender shouldBe ConversationMessageSender.USER
        }

        @Test
        fun `200 - should save multiple messages with correct order`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.A2)
            )

            val conversation = createConversation(authenticatedUser)

            val message1Id = UUID.randomUUID()
            val message1Content = "First message"
            ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = message1Id,
                    content = message1Content,
                    messageOrder = 0
                ),
                user = authenticatedUser
            )

            val message2Id = UUID.randomUUID()
            val message2Content = "Second message"
            ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = message2Id,
                    content = message2Content,
                    messageOrder = 2
                ),
                user = authenticatedUser
            )

            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            updatedConversation.messages shouldHaveSize 2
            updatedConversation.messages[0].messageOrder shouldBe 0
            updatedConversation.messages[0].content shouldBe message1Content
            updatedConversation.messages[1].messageOrder shouldBe 2
            updatedConversation.messages[1].content shouldBe message2Content
        }

        @Test
        fun `200 - should save message with frontend-generated UUID`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B1)
            )

            val conversation = createConversation(authenticatedUser)
            val customMessageId = UUID.fromString("12345678-1234-1234-1234-123456789012")

            val response = ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = customMessageId,
                    content = "This is a test message with a custom ID that I'm using to verify the conversation message saving functionality. I want to make sure that the system properly handles messages with pre-assigned IDs and stores them correctly in the database. This message is intentionally longer to avoid any issues with message length validation or sabotage detection mechanisms.",
                    messageOrder = 0
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body!!.id shouldBe customMessageId
        }

        @Test
        fun `200 - returned DTO should contain all required fields`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)
            val messageId = UUID.randomUUID()

            val response = ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = messageId,
                    content = "This is a comprehensive test message that I'm writing to thoroughly test the conversation message saving functionality. I want to ensure that the system properly handles longer messages with appropriate content, maintains the correct message order, and validates all the required fields correctly. This detailed message should help verify that the message persistence layer works as expected.",
                    messageOrder = 5
                ),
                user = authenticatedUser
            )

            val dto = response.body!!
            dto.id shouldNotBe null
            dto.content shouldNotBe null
            dto.messageOrder shouldNotBe null
            dto.sender shouldNotBe null
            dto.createdAt shouldNotBe null
        }

        @Test
        fun `200 - should handle long message content`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.C2)
            )

            val conversation = createConversation(authenticatedUser)
            val messageId = UUID.randomUUID()
            val longMessage = "Lorem ipsum dolor sit amet. ".repeat(50) // ~1400 chars

            val response = ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = messageId,
                    content = longMessage,
                    messageOrder = 0
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body!!.content shouldBe longMessage
        }

        @Test
        fun `200 - saving user message should bump conversation updatedAt`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)
            val updatedAtBefore = conversation.updatedAt

            ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = UUID.randomUUID(),
                    content = TestData.USER_MESSAGE,
                    messageOrder = 0
                ),
                user = authenticatedUser
            )

            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            updatedConversation.updatedAt.isAfter(updatedAtBefore) shouldBe true
        }
    }

    @Nested
    @DisplayName("Negative")
    inner class Negative {
        @Test
        fun `401 - anonymous user cannot save message`() {
            val response = ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = UUID.randomUUID(),
                    messageId = UUID.randomUUID(),
                    content = "This is a test message for verifying authentication and authorization mechanisms in the conversation system. I'm deliberately testing what happens when an unauthorized user attempts to save a message to a conversation. This longer message ensures we're not triggering any sabotage detection while properly testing the security boundaries of our application.",
                    messageOrder = 0
                ),
                user = null
            )

            response.status shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        fun `404 - cannot save message to non-existent conversation`() {
            val authenticatedUser = mockAuthenticatedUser()

            val response = ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = UUID.randomUUID(),
                    messageId = UUID.randomUUID(),
                    content = "This is a test message designed to verify the system's behavior when attempting to save a message to a conversation that doesn't exist in the database. I want to ensure that the application correctly handles this edge case and returns the appropriate 404 status code. This comprehensive message also helps avoid triggering any sabotage detection mechanisms that might interfere with the test.",
                    messageOrder = 0
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `404 - user cannot save message to another user's conversation`() {
            val owner = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )
            val otherUser = mockAuthenticatedUser()

            val conversation = createConversation(owner)

            val response = ongoingConversationAPIClient.saveUserMessage(
                body = SaveUserConversationMessageRequest(
                    conversationId = conversation.id,
                    messageId = UUID.randomUUID(),
                    content = "This is a test message being sent by an unauthorized user who should not have access to this conversation. I'm verifying that the system properly enforces ownership and access control rules to prevent users from saving messages to conversations they don't own. This comprehensive test message ensures we're properly testing security boundaries while avoiding any sabotage detection issues.",
                    messageOrder = 0
                ),
                user = otherUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }
    }
}
