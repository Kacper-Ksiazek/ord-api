package com.ord.controllers.conversations.ongoing_conversation

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.features.conversation.api.requests.CreateConversationRequest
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

@DisplayName("- OngoingConversationController [POST] /api/v1/conversations/ongoing/ai/initialize - initialize conversation with AI message")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
class TestOngoingConversationFacadeInitialize @Autowired constructor(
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
        fun `200 - should initialize conversation with additional context`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = conversationAPIClient.createConversation(
                body = CreateConversationRequest(
                    topic = "Climate change impacts",
                    additionalContext = "Focus on renewable energy solutions",
                    language = TestData.LANGUAGE,
                    tone = TestData.TONE,
                    type = TestData.TYPE,
                    aiInterlocutorName = TestData.AI_INTERLOCUTOR_NAME,
                    aiInterlocutorAvatarId = TestData.AI_INTERLOCUTOR_AVATAR_ID
                ),
                user = authenticatedUser
            ).body!!

            val response = ongoingConversationAPIClient.initializeConversationByAI(
                conversationId = conversation.id,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null
            response.body!!.shouldNotBeBlank()

            assertAiProviderUsageLogCreated(authenticatedUser.userInfo.id, "CONVERSATION_INITIALIZE")
        }

        @Test
        fun `200 - should initialize conversation without additional context`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.A2)
            )

            val conversation = conversationAPIClient.createConversation(
                body = CreateConversationRequest(
                    topic = "Daily routines",
                    additionalContext = null,
                    language = TestData.LANGUAGE,
                    tone = TestData.TONE,
                    type = TestData.TYPE,
                    aiInterlocutorName = TestData.AI_INTERLOCUTOR_NAME,
                    aiInterlocutorAvatarId = TestData.AI_INTERLOCUTOR_AVATAR_ID
                ),
                user = authenticatedUser
            ).body!!

            val response = ongoingConversationAPIClient.initializeConversationByAI(
                conversationId = conversation.id,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null
            response.body!!.shouldNotBeBlank()
        }

        @Test
        fun `200 - initialized message should be persisted`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.A2)
            )

            val conversation = createConversation(authenticatedUser)

            ongoingConversationAPIClient.initializeConversationByAI(
                conversationId = conversation.id,
                user = authenticatedUser
            )

            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            updatedConversation.messages shouldHaveSize 1
            updatedConversation.messages[0].sender shouldBe ConversationMessageSender.AI
            updatedConversation.messages[0].content.shouldNotBeBlank()
        }
    }

    @Nested
    @DisplayName("Negative")
    inner class Negative {
        @Test
        fun `401 - anonymous user cannot initialize conversation`() {
            val response = ongoingConversationAPIClient.initializeConversationByAI(
                conversationId = UUID.randomUUID(),
                user = null
            )

            response.status shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        fun `404 - cannot initialize non-existent conversation`() {
            val authenticatedUser = mockAuthenticatedUser()

            val response = ongoingConversationAPIClient.initializeConversationByAI(
                conversationId = UUID.randomUUID(),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `404 - user cannot initialize another user's conversation`() {
            val owner = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )
            val otherUser = mockAuthenticatedUser()

            val conversation = createConversation(owner)

            val response = ongoingConversationAPIClient.initializeConversationByAI(
                conversationId = conversation.id,
                user = otherUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `400 - cannot initialize already initialized conversation`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            ongoingConversationAPIClient.initializeConversationByAI(
                conversationId = conversation.id,
                user = authenticatedUser
            )

            val response = ongoingConversationAPIClient.initializeConversationByAI(
                conversationId = conversation.id,
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.BAD_REQUEST
        }
    }
}
