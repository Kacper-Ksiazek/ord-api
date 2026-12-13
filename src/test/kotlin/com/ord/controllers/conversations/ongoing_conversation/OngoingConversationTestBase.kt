package com.ord.controllers.conversations.ongoing_conversation

import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.ControllerTestBase
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.security.UserRepository
import com.ord.features.conversation.api.requests.CreateConversationRequest
import com.ord.features.conversation.models.conversation.ConversationDTO
import com.ord.features.conversation.models.conversation.enums.ConversationTone
import com.ord.features.conversation.models.conversation.enums.ConversationType
import com.ord.features.conversation.models.conversation_message.enums.ConversationMessageSender
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
import com.ord.testing_utils.api.clients.ConversationAPIClient
import com.ord.testing_utils.api.clients.OngoingConversationAPIClient
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import org.springframework.r2dbc.core.DatabaseClient
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID

/**
 * Shared setup for the ongoing-conversation controller tests. They are split into one class per endpoint
 * (TestOngoingConversation*), so the slow, OpenAI-bound groups can run in parallel with each other.
 */
abstract class OngoingConversationTestBase(
    protected val conversationRepository: ConversationRepository,
    protected val conversationMessageRepository: ConversationMessageRepository,
    protected val databaseClient: DatabaseClient,
    webClient: WebTestClient,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : ControllerTestBase(
    webClient = webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
) {
    protected val ongoingConversationAPIClient = OngoingConversationAPIClient(webClient)
    protected val conversationAPIClient = ConversationAPIClient(webClient)

    object TestData {
        const val TOPIC = "Discussing weekend plans"
        val LANGUAGE = LanguageName.ENGLISH
        val TYPE = ConversationType.SMALL_TALK
        val TONE = ConversationTone.FRIENDLY
        const val AI_INTERLOCUTOR_NAME = "Dr. Smith"
        const val AI_INTERLOCUTOR_AVATAR_ID = "AVATAR_ALPHA"
        const val USER_MESSAGE = "I went to the park yesterday and it was absolutely beautiful. The weather was perfect - sunny with a light breeze. I spent several hours walking around the lake, watching the ducks and enjoying the peaceful atmosphere. There were families having picnics on the grass, children playing on the swings, and joggers running along the paths. I brought a book with me and found a nice bench under a big oak tree where I sat and read for a while. It was such a relaxing and enjoyable afternoon that I'm definitely planning to go back there again this weekend."
        const val AI_MESSAGE = "That sounds lovely! What did you do there?"
    }

    protected fun createConversation(user: MockedAuthenticatedUser): ConversationDTO {
        val request = CreateConversationRequest(
            topic = TestData.TOPIC,
            additionalContext = null,
            language = TestData.LANGUAGE,
            tone = TestData.TONE,
            type = TestData.TYPE,
            aiInterlocutorName = TestData.AI_INTERLOCUTOR_NAME,
            aiInterlocutorAvatarId = TestData.AI_INTERLOCUTOR_AVATAR_ID
        )

        return conversationAPIClient.createConversation(
            body = request,
            user = user
        ).body!!
    }

    protected fun saveUserMessage(
        conversationId: UUID,
        content: String,
        messageOrder: Int
    ): UUID {
        val messageId = UUID.randomUUID()

        databaseClient.sql(
            """
            INSERT INTO conversation_messages (id, content, message_order, sender, conversation_id, created_at)
            VALUES (:id, :content, :messageOrder, :sender, :conversationId, :createdAt)
        """
        )
            .bind("id", messageId)
            .bind("content", content)
            .bind("messageOrder", messageOrder)
            .bind("sender", ConversationMessageSender.USER.name)
            .bind("conversationId", conversationId)
            .bind("createdAt", java.time.Instant.now())
            .fetch()
            .rowsUpdated()
            .block()

        return messageId
    }

    /**
     * Stores the conversation's opening AI message (order 0) directly in the database. Use it when a test only
     * needs an initialized conversation as setup: calling the initialize endpoint would cost an OpenAI call.
     */
    protected fun seedOpeningAIMessage(conversationId: UUID): UUID =
        saveAIMessage(conversationId = conversationId, content = TestData.AI_MESSAGE, messageOrder = 0)

    protected fun saveAIMessage(
        conversationId: UUID,
        content: String,
        messageOrder: Int
    ): UUID {
        val messageId = UUID.randomUUID()

        databaseClient.sql(
            """
            INSERT INTO conversation_messages (id, content, message_order, sender, conversation_id, created_at)
            VALUES (:id, :content, :messageOrder, :sender, :conversationId, :createdAt)
        """
        )
            .bind("id", messageId)
            .bind("content", content)
            .bind("messageOrder", messageOrder)
            .bind("sender", ConversationMessageSender.AI.name)
            .bind("conversationId", conversationId)
            .bind("createdAt", java.time.Instant.now())
            .fetch()
            .rowsUpdated()
            .block()

        return messageId
    }
}
