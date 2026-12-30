package com.ord.controllers.conversations.ongoing_conversation

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.security.UserRepository
import com.ord.features.conversation.api.requests.FindUsedPhrasesRequest
import com.ord.features.conversation.api.requests.ReviewPracticeAnswerRequest
import com.ord.features.conversation.api.requests.SuggestConversationRepliesRequest
import com.ord.features.conversation.repositories.ConversationMessageRepository
import com.ord.features.conversation.repositories.ConversationRepository
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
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

@DisplayName("- OngoingConversationController [POST] /api/v1/conversations/ongoing/user/* - suggest replies, review practice answers, find used phrases")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
class TestConversationPracticeFacade @Autowired constructor(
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

    private fun reviewRequest(conversationId: UUID, answer: String = "I have really been wanting to read") =
        ReviewPracticeAnswerRequest(
            conversationId = conversationId,
            sentence = "I'm really been wanting to read more.",
            phrase = "I'm really been wanting to read",
            correctForm = "I've really been wanting to read",
            answer = answer
        )

    private fun usedPhrasesRequest(conversationId: UUID, phrases: List<String> = listOf("gravitate towards", "birds of prey")) =
        FindUsedPhrasesRequest(
            conversationId = conversationId,
            message = "I have always gravitated towards the mountains.",
            phrases = phrases
        )

    @Nested
    @DisplayName("Positive")
    inner class Positive {
        @Test
        fun `200 - should suggest three different replies`() {
            val user = mockAuthenticatedUser()
            val conversation = createConversation(user)
            seedOpeningAIMessage(conversation.id)

            val response = ongoingConversationAPIClient.suggestReplies(
                body = SuggestConversationRepliesRequest(conversationId = conversation.id),
                user = user
            )

            response.status shouldBe HttpStatus.OK
            val replies = response.body!!.replies
            replies shouldHaveSize 3
            replies.map { it.message }.toSet() shouldHaveSize 3
            replies.all { it.idea.isNotBlank() && it.message.isNotBlank() } shouldBe true
            assertAiProviderUsageLogCreated(user.userInfo.id, "CONVERSATION_SUGGEST_REPLIES")
        }

        @Test
        fun `200 - should accept a correct version that differs from the suggested one`() {
            val user = mockAuthenticatedUser()
            val conversation = createConversation(user)

            val response = ongoingConversationAPIClient.reviewPracticeAnswer(
                body = reviewRequest(conversation.id),
                user = user
            )

            response.status shouldBe HttpStatus.OK
            response.body!!.accepted shouldBe true
            response.body.feedback.isNotBlank() shouldBe true
            assertAiProviderUsageLogCreated(user.userInfo.id, "CONVERSATION_REVIEW_PRACTICE_ANSWER")
        }

        @Test
        fun `200 - should find a phrase used in another form and return only requested phrases`() {
            val user = mockAuthenticatedUser()
            val conversation = createConversation(user)

            val response = ongoingConversationAPIClient.findUsedPhrases(
                body = usedPhrasesRequest(conversation.id),
                user = user
            )

            response.status shouldBe HttpStatus.OK
            response.body!!.usedPhrases shouldBe listOf("gravitate towards")
            assertAiProviderUsageLogCreated(user.userInfo.id, "CONVERSATION_FIND_USED_PHRASES")
        }

        @Test
        fun `200 - blank and too long phrases should be skipped`() {
            val user = mockAuthenticatedUser()
            val conversation = createConversation(user)
            val oddPhrases = listOf("", "  ", "a".repeat(201))

            with(ongoingConversationAPIClient.findUsedPhrases(usedPhrasesRequest(conversation.id, oddPhrases), user)) {
                status shouldBe HttpStatus.OK
                body!!.usedPhrases shouldBe emptyList()
            }
            assertAiProviderUsageLogNotCreated(user.userInfo.id, "CONVERSATION_FIND_USED_PHRASES")

            ongoingConversationAPIClient
                .findUsedPhrases(usedPhrasesRequest(conversation.id, oddPhrases + "gravitate towards"), user)
                .body!!.usedPhrases shouldBe listOf("gravitate towards")
        }
    }

    @Nested
    @DisplayName("Negative")
    inner class Negative {
        @Test
        fun `401 - anonymous user cannot use any of the endpoints`() {
            val id = UUID.randomUUID()

            listOf(
                ongoingConversationAPIClient.suggestReplies(SuggestConversationRepliesRequest(id)).status,
                ongoingConversationAPIClient.reviewPracticeAnswer(reviewRequest(id)).status,
                ongoingConversationAPIClient.findUsedPhrases(usedPhrasesRequest(id)).status
            ).toSet() shouldBe setOf(HttpStatus.UNAUTHORIZED)
        }

        @Test
        fun `404 - user cannot use another user's conversation`() {
            val id = createConversation(mockAuthenticatedUser()).id
            seedOpeningAIMessage(id)
            val otherUser = mockAuthenticatedUser()

            listOf(
                ongoingConversationAPIClient.suggestReplies(SuggestConversationRepliesRequest(id), otherUser).status,
                ongoingConversationAPIClient.reviewPracticeAnswer(reviewRequest(id), otherUser).status,
                ongoingConversationAPIClient.findUsedPhrases(usedPhrasesRequest(id), otherUser).status
            ).toSet() shouldBe setOf(HttpStatus.NOT_FOUND)
        }

        @Test
        fun `400 - cannot suggest replies before the conversation has started`() {
            val user = mockAuthenticatedUser()
            val conversation = createConversation(user)

            ongoingConversationAPIClient.suggestReplies(
                body = SuggestConversationRepliesRequest(conversationId = conversation.id),
                user = user
            ).status shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        fun `400 - blank answer and empty phrase list are rejected`() {
            val user = mockAuthenticatedUser()
            val conversation = createConversation(user)

            ongoingConversationAPIClient.reviewPracticeAnswer(reviewRequest(conversation.id, answer = " "), user)
                .status shouldBe HttpStatus.BAD_REQUEST
            ongoingConversationAPIClient.findUsedPhrases(usedPhrasesRequest(conversation.id, phrases = emptyList()), user)
                .status shouldBe HttpStatus.BAD_REQUEST
        }
    }
}
