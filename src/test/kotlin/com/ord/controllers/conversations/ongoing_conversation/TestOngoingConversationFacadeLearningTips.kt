package com.ord.controllers.conversations.ongoing_conversation

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.features.conversation.api.requests.GetLearningTipsForAIMessageRequest
import com.ord.features.conversation.models.conversation_message.ConversationAIMessageDTO
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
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

@DisplayName("- OngoingConversationController [POST] /api/v1/conversations/ongoing/ai/generate-learning-tips - generate learning tips for AI message")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
class TestOngoingConversationFacadeLearningTips @Autowired constructor(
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
        fun `200 - should generate learning tips for latest AI message`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val aiMessageId = saveAIMessage(
                conversationId = conversation.id,
                content = "That sounds wonderful! Could you describe the scenery in more detail? What makes this place so special to you?",
                messageOrder = 1
            )

            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            response.body shouldNotBe null
            response.body!!.grammarTips shouldNotBe null
            response.body.vocabularyTips shouldNotBe null
            response.body.phraseTips shouldNotBe null

            // Verify the tips were added to the latest AI message
            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            val tippedMessage = updatedConversation.messages.find { it.id == aiMessageId }
            tippedMessage shouldNotBe null
            (tippedMessage!! as ConversationAIMessageDTO).learningTips shouldNotBe null

            assertAiProviderUsageLogCreated(authenticatedUser.userInfo.id, "CONVERSATION_GENERATE_AI_MESSAGE_LEARNING_TIPS")
        }

        @Test
        fun `200 - should return all tip categories with proper structure`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.C1)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            saveAIMessage(
                conversationId = conversation.id,
                content = "It's fascinating how you've described the atmosphere. The way you mentioned the oak tree and the peaceful surroundings really paints a vivid picture. Have you considered visiting other parks in the area?",
                messageOrder = 1
            )

            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK
            val tips = response.body!!

            tips.grammarTips shouldNotBe null
            tips.vocabularyTips shouldNotBe null
            tips.phraseTips shouldNotBe null
        }

        @Test
        fun `200 - learning tips should be persisted and linked to message`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val aiMessageId = saveAIMessage(
                conversationId = conversation.id,
                content = "That's wonderful! I'd love to hear more about your experience. What was your favorite part of the visit?",
                messageOrder = 1
            )

            ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            val aiMessage = updatedConversation.messages.find { it.id == aiMessageId }
            aiMessage shouldNotBe null
            (aiMessage!! as ConversationAIMessageDTO).learningTips shouldNotBe null
        }

        @Test
        fun `200 - should work with different language proficiency levels`() {
            val proficiencyLevels = listOf(
                LanguageProficiencyLevel.A2,
                LanguageProficiencyLevel.B2,
                LanguageProficiencyLevel.C1
            )

            proficiencyLevels.forEach { level ->
                val authenticatedUser = mockAuthenticatedUser(
                    languages = mapOf(TestData.LANGUAGE to level)
                )

                val conversation = createConversation(authenticatedUser)

                seedOpeningAIMessage(conversation.id)

                saveAIMessage(
                    conversationId = conversation.id,
                    content = "That sounds lovely! What did you enjoy most?",
                    messageOrder = 1
                )

                val response = ongoingConversationAPIClient.generateLearningTips(
                    body = GetLearningTipsForAIMessageRequest(
                        conversationId = conversation.id
                    ),
                    user = authenticatedUser
                )

                response.status shouldBe HttpStatus.OK
                response.body shouldNotBe null
            }
        }

        @Test
        fun `200 - returned DTO should contain all required fields`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            saveAIMessage(
                conversationId = conversation.id,
                content = "That's great! The park sounds like a perfect place to relax and enjoy nature.",
                messageOrder = 1
            )

            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            val dto = response.body!!
            dto.grammarTips shouldNotBe null
            dto.vocabularyTips shouldNotBe null
            dto.phraseTips shouldNotBe null
        }

        @Test
        fun `200 - should handle AI messages with various content lengths`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.C2)
            )

            val conversation = createConversation(authenticatedUser)

            seedOpeningAIMessage(conversation.id)

            val shortMessage = saveAIMessage(
                conversationId = conversation.id,
                content = "That's nice!",
                messageOrder = 1
            )

            val longMessage = saveAIMessage(
                conversationId = conversation.id,
                content = "It's absolutely wonderful to hear about your park experience! The way you've described the serene atmosphere, with the ducks gliding across the lake and families enjoying their time together, really brings the scene to life. I can almost picture the majestic oak tree providing shade as you sat there immersed in your book. Nature has such a remarkable way of rejuvenating our spirits, doesn't it?",
                messageOrder = 3
            )

            // Generate tips for long message first (it's the latest)
            val longResponse = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            // Generate tips for short message (now it's the latest without tips)
            val shortResponse = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            shortResponse.status shouldBe HttpStatus.OK
            shortResponse.body shouldNotBe null
            longResponse.status shouldBe HttpStatus.OK
            longResponse.body shouldNotBe null
        }

        @Test
        fun `200 - should generate tips for latest AI message when multiple untipped messages exist`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            // Initialize - creates AI message at order 0
            seedOpeningAIMessage(conversation.id)

            // Add another AI message at order 1
            val olderMessageId = saveAIMessage(
                conversationId = conversation.id,
                content = "This is an older message",
                messageOrder = 1
            )

            // Add latest AI message at order 2
            val latestMessageId = saveAIMessage(
                conversationId = conversation.id,
                content = "This is the latest message",
                messageOrder = 2
            )

            // Generate tips - should target latest message (order 2)
            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.OK

            // Verify tips were added to latest message only
            val updatedConversation = conversationAPIClient.getConversationById(
                conversationId = conversation.id,
                user = authenticatedUser
            ).body!!

            val latestMessage = updatedConversation.messages.find { it.id == latestMessageId }
            val olderMessage = updatedConversation.messages.find { it.id == olderMessageId }

            latestMessage shouldNotBe null
            (latestMessage!! as ConversationAIMessageDTO).learningTips shouldNotBe null
            olderMessage shouldNotBe null
            (olderMessage!! as ConversationAIMessageDTO).learningTips shouldBe null  // Older message should not have tips
        }
    }

    @Nested
    @DisplayName("Negative")
    inner class Negative {
        @Test
        fun `401 - anonymous user cannot generate learning tips`() {
            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = UUID.randomUUID()
                ),
                user = null
            )

            response.status shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        fun `404 - cannot generate learning tips for non-existent conversation`() {
            val authenticatedUser = mockAuthenticatedUser()

            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = UUID.randomUUID()
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `404 - user cannot generate learning tips for another user's conversation`() {
            val owner = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )
            val otherUser = mockAuthenticatedUser()

            val conversation = createConversation(owner)

            seedOpeningAIMessage(conversation.id)

            saveAIMessage(
                conversationId = conversation.id,
                content = "That sounds wonderful!",
                messageOrder = 1
            )

            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = otherUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `404 - cannot generate learning tips when no AI messages exist in conversation`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            // Create conversation but don't initialize (no AI messages)
            val conversation = createConversation(authenticatedUser)

            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        fun `404 - cannot generate learning tips when all AI messages already have tips`() {
            val authenticatedUser = mockAuthenticatedUser(
                languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
            )

            val conversation = createConversation(authenticatedUser)

            // Initialize conversation - creates first AI message
            seedOpeningAIMessage(conversation.id)

            // Generate learning tips for the AI message
            ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            // Try to generate tips again - should fail (all messages have tips)
            val response = ongoingConversationAPIClient.generateLearningTips(
                body = GetLearningTipsForAIMessageRequest(
                    conversationId = conversation.id
                ),
                user = authenticatedUser
            )

            response.status shouldBe HttpStatus.NOT_FOUND
        }
    }
}
