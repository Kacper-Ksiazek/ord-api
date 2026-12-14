package com.ord.controllers.conversations.ongoing_conversation

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.features.conversation.api.requests.CreateAIConversationMessageRequest
import com.ord.features.conversation.api.requests.GetAnalysisForUserConversationMessageRequest
import com.ord.features.conversation.api.requests.GetLearningTipsForAIMessageRequest
import com.ord.features.conversation.api.requests.SaveUserConversationMessageRequest
import com.ord.features.conversation.models.conversation_message.ConversationAIMessageDTO
import com.ord.features.conversation.models.conversation_message.ConversationUserMessageDTO
import com.ord.features.conversation.models.conversation_message.enums.ConversationMessageSender
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.http.HttpStatus
import org.springframework.r2dbc.core.DatabaseClient
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID

@DisplayName("- OngoingConversationController Integration - Full conversation flow")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
class TestOngoingConversationFacadeFullFlow @Autowired constructor(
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

    @Test
    fun `should complete full conversation cycle`() {
        val authenticatedUser = mockAuthenticatedUser(
            languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
        )

        val conversation = createConversation(authenticatedUser)

        val aiInit = ongoingConversationAPIClient.initializeConversationByAI(
            conversationId = conversation.id,
            user = authenticatedUser
        )
        aiInit.status shouldBe HttpStatus.OK

        // First user message - save, get AI response, and get feedback
        val userMessageId1 = UUID.randomUUID()
        val userMessageContent1 = "I went to the beach last weekend."

        ongoingConversationAPIClient.saveUserMessage(
            body = SaveUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId1,
                content = userMessageContent1,
                messageOrder = 1
            ),
            user = authenticatedUser
        )

        val aiMessage1 = ongoingConversationAPIClient.requestAIMessage(
            body = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 2,  // AI message order
                latestUserMessage = userMessageContent1
            ),
            user = authenticatedUser
        )
        aiMessage1.status shouldBe HttpStatus.OK

        val userAnalysis1 = ongoingConversationAPIClient.generateAnalysis(
            body = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId1,
                messageOrder = 1,
                latestAIMessage = aiInit.body
            ),
            user = authenticatedUser
        )
        userAnalysis1.status shouldBe HttpStatus.OK

        // Second user message - save, get AI response, and get feedback
        val userMessageId2 = UUID.randomUUID()
        val userMessageContent2 = "Yes, it was very relaxing and sunny."

        ongoingConversationAPIClient.saveUserMessage(
            body = SaveUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId2,
                content = userMessageContent2,
                messageOrder = 3
            ),
            user = authenticatedUser
        )

        val aiMessage2 = ongoingConversationAPIClient.requestAIMessage(
            body = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 4,  // AI message order
                latestUserMessage = userMessageContent2
            ),
            user = authenticatedUser
        )
        aiMessage2.status shouldBe HttpStatus.OK

        val userAnalysis2 = ongoingConversationAPIClient.generateAnalysis(
            body = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId2,
                messageOrder = 3,
                latestAIMessage = aiMessage1.body
            ),
            user = authenticatedUser
        )
        userAnalysis2.status shouldBe HttpStatus.OK

        val finalConversation = conversationAPIClient.getConversationById(
            conversationId = conversation.id,
            user = authenticatedUser
        ).body!!

        finalConversation.messages shouldHaveSize 5
        finalConversation.messages[0].sender shouldBe ConversationMessageSender.AI
        finalConversation.messages[1].sender shouldBe ConversationMessageSender.USER
        finalConversation.messages[2].sender shouldBe ConversationMessageSender.AI
        finalConversation.messages[3].sender shouldBe ConversationMessageSender.USER
        finalConversation.messages[4].sender shouldBe ConversationMessageSender.AI

        (finalConversation.messages[1] as ConversationUserMessageDTO).analysis shouldNotBe null
        (finalConversation.messages[3] as ConversationUserMessageDTO).analysis shouldNotBe null
    }

    @Test
    fun `should maintain message order throughout conversation`() {
        val authenticatedUser = mockAuthenticatedUser(
            languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.C1)
        )

        val conversation = createConversation(authenticatedUser)

        ongoingConversationAPIClient.initializeConversationByAI(
            conversationId = conversation.id,
            user = authenticatedUser
        )

        val userMessageId1 = UUID.randomUUID()
        val firstMessageContent = "This is my first message in this conversation and I wanted to share my thoughts about the topic we're discussing. I've been thinking about this for quite some time now and I have several interesting points to make. Let me start by explaining my perspective on the matter and provide some context that will help you understand where I'm coming from with my analysis."
        ongoingConversationAPIClient.saveUserMessage(
            body = SaveUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId1,
                content = firstMessageContent,
                messageOrder = 1
            ),
            user = authenticatedUser
        )

        ongoingConversationAPIClient.requestAIMessage(
            body = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 2,
                latestUserMessage = firstMessageContent
            ),
            user = authenticatedUser
        )

        ongoingConversationAPIClient.generateAnalysis(
            body = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId1,
                messageOrder = 1
            ),
            user = authenticatedUser
        )

        val userMessageId2 = UUID.randomUUID()
        val secondMessageContent = "Now I'd like to follow up on my previous message with some additional thoughts and observations. Building on what I mentioned earlier, I want to delve deeper into the specific aspects of this topic that I find particularly interesting. There are several key points that I believe warrant further discussion and I'd like to explore each of them in detail."
        ongoingConversationAPIClient.saveUserMessage(
            body = SaveUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId2,
                content = secondMessageContent,
                messageOrder = 3
            ),
            user = authenticatedUser
        )

        ongoingConversationAPIClient.requestAIMessage(
            body = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 4,
                latestUserMessage = secondMessageContent
            ),
            user = authenticatedUser
        )

        ongoingConversationAPIClient.generateAnalysis(
            body = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId2,
                messageOrder = 3
            ),
            user = authenticatedUser
        )

        val finalConversation = conversationAPIClient.getConversationById(
            conversationId = conversation.id,
            user = authenticatedUser
        ).body!!

        finalConversation.messages[0].messageOrder shouldBe 0
        finalConversation.messages[1].messageOrder shouldBe 1
        finalConversation.messages[2].messageOrder shouldBe 2
        finalConversation.messages[3].messageOrder shouldBe 3
        finalConversation.messages[4].messageOrder shouldBe 4
    }

    @Test
    fun `should generate both feedback and learning tips in same conversation`() {
        val authenticatedUser = mockAuthenticatedUser(
            languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.B2)
        )

        val conversation = createConversation(authenticatedUser)

        val aiInit = ongoingConversationAPIClient.initializeConversationByAI(
            conversationId = conversation.id,
            user = authenticatedUser
        )
        aiInit.status shouldBe HttpStatus.OK

        val userMessageId = UUID.randomUUID()
        val userMessageContent = "I went to the park yesterday and had a wonderful time enjoying the beautiful scenery."

        ongoingConversationAPIClient.saveUserMessage(
            body = SaveUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId,
                content = userMessageContent,
                messageOrder = 1
            ),
            user = authenticatedUser
        )

        val aiMessageResponse = ongoingConversationAPIClient.requestAIMessage(
            body = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 2,
                latestUserMessage = userMessageContent
            ),
            user = authenticatedUser
        )
        aiMessageResponse.status shouldBe HttpStatus.OK

        val analysisResponse = ongoingConversationAPIClient.generateAnalysis(
            body = GetAnalysisForUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessageId,
                messageOrder = 1,
                latestAIMessage = aiInit.body
            ),
            user = authenticatedUser
        )
        analysisResponse.status shouldBe HttpStatus.OK

        val finalConversation = conversationAPIClient.getConversationById(
            conversationId = conversation.id,
            user = authenticatedUser
        ).body!!

        val aiMessageId = finalConversation.messages.find { it.messageOrder == 2 }!!.id

        val learningTipsResponse = ongoingConversationAPIClient.generateLearningTips(
            body = GetLearningTipsForAIMessageRequest(
                conversationId = conversation.id
            ),
            user = authenticatedUser
        )
        learningTipsResponse.status shouldBe HttpStatus.OK

        val updatedConversation = conversationAPIClient.getConversationById(
            conversationId = conversation.id,
            user = authenticatedUser
        ).body!!

        val userMessage = updatedConversation.messages.find { it.id == userMessageId }!!
        val aiMessage = updatedConversation.messages.find { it.id == aiMessageId }!!

        (userMessage as ConversationUserMessageDTO).analysis shouldNotBe null
        (aiMessage as ConversationAIMessageDTO).learningTips shouldNotBe null
    }

    @Test
    fun `should generate learning tips for multiple AI messages`() {
        val authenticatedUser = mockAuthenticatedUser(
            languages = mapOf(TestData.LANGUAGE to LanguageProficiencyLevel.C1)
        )

        val conversation = createConversation(authenticatedUser)

        val aiInit = ongoingConversationAPIClient.initializeConversationByAI(
            conversationId = conversation.id,
            user = authenticatedUser
        )
        aiInit.status shouldBe HttpStatus.OK

        val userMessage1Id = UUID.randomUUID()
        val userMessage1Content = "I love reading books about history and science."

        ongoingConversationAPIClient.saveUserMessage(
            body = SaveUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessage1Id,
                content = userMessage1Content,
                messageOrder = 1
            ),
            user = authenticatedUser
        )

        val aiMessage1Response = ongoingConversationAPIClient.requestAIMessage(
            body = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 2,
                latestUserMessage = userMessage1Content
            ),
            user = authenticatedUser
        )
        aiMessage1Response.status shouldBe HttpStatus.OK

        val conversationAfterFirstExchange = conversationAPIClient.getConversationById(
            conversationId = conversation.id,
            user = authenticatedUser
        ).body!!

        val aiMessage1Id = conversationAfterFirstExchange.messages.find { it.messageOrder == 2 }!!.id

        val learningTips1 = ongoingConversationAPIClient.generateLearningTips(
            body = GetLearningTipsForAIMessageRequest(
                conversationId = conversation.id
            ),
            user = authenticatedUser
        )
        learningTips1.status shouldBe HttpStatus.OK

        val userMessage2Id = UUID.randomUUID()
        val userMessage2Content = "What topics interest you the most?"

        ongoingConversationAPIClient.saveUserMessage(
            body = SaveUserConversationMessageRequest(
                conversationId = conversation.id,
                messageId = userMessage2Id,
                content = userMessage2Content,
                messageOrder = 3
            ),
            user = authenticatedUser
        )

        val aiMessage2Response = ongoingConversationAPIClient.requestAIMessage(
            body = CreateAIConversationMessageRequest(
                conversationId = conversation.id,
                messageOrder = 4,
                latestUserMessage = userMessage2Content
            ),
            user = authenticatedUser
        )
        aiMessage2Response.status shouldBe HttpStatus.OK

        val conversationAfterSecondExchange = conversationAPIClient.getConversationById(
            conversationId = conversation.id,
            user = authenticatedUser
        ).body!!

        val aiMessage2Id = conversationAfterSecondExchange.messages.find { it.messageOrder == 4 }!!.id

        val learningTips2 = ongoingConversationAPIClient.generateLearningTips(
            body = GetLearningTipsForAIMessageRequest(
                conversationId = conversation.id
            ),
            user = authenticatedUser
        )
        learningTips2.status shouldBe HttpStatus.OK

        val finalConversation = conversationAPIClient.getConversationById(
            conversationId = conversation.id,
            user = authenticatedUser
        ).body!!

        val aiMsg1 = finalConversation.messages.find { it.id == aiMessage1Id }!!
        val aiMsg2 = finalConversation.messages.find { it.id == aiMessage2Id }!!

        (aiMsg1 as ConversationAIMessageDTO).learningTips shouldNotBe null
        (aiMsg2 as ConversationAIMessageDTO).learningTips shouldNotBe null
    }
}
