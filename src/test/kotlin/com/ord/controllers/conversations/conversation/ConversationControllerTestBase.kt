package com.ord.controllers.conversations.conversation

import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.ControllerTestBase
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.features.conversation.models.conversation.ConversationEntity
import com.ord.features.conversation.models.conversation.enums.ConversationTone
import com.ord.features.conversation.models.conversation.enums.ConversationType
import com.ord.features.conversation.repositories.ConversationRepository
import com.ord.testing_utils.api.clients.ConversationAPIClient
import java.util.*
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

/**
 * Shared setup for the ConversationController tests, which are split into several classes so that they can run in parallel.
 */
abstract class ConversationControllerTestBase(
    protected val conversationRepository: ConversationRepository,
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
    protected val conversationAPIClient = ConversationAPIClient(webClient)

    object TestData {
        const val TOPIC = "Discussing the weather and climate change"
        const val ADDITIONAL_CONTEXT = "Focus on environmental impact"
        val LANGUAGE = LanguageName.ENGLISH
        val TYPE = ConversationType.SMALL_TALK
        val TONE = ConversationTone.FRIENDLY
        const val AI_INTERLOCUTOR_NAME = "Dr. Smith"
        const val AI_INTERLOCUTOR_AVATAR_ID = "AVATAR_ALPHA"
    }

    protected fun createConversationEntity(
        userId: UUID,
        topic: String = TestData.TOPIC,
        additionalContext: String? = TestData.ADDITIONAL_CONTEXT,
        language: LanguageName = TestData.LANGUAGE,
        proficiencyLevel: LanguageProficiencyLevel = LanguageProficiencyLevel.B2,
        type: ConversationType = TestData.TYPE,
        tone: ConversationTone = TestData.TONE,
        aiInterlocutorName: String = TestData.AI_INTERLOCUTOR_NAME,
        aiInterlocutorAvatarId: String = TestData.AI_INTERLOCUTOR_AVATAR_ID,
        updatedAt: java.time.Instant = java.time.Instant.now()
    ): ConversationEntity {
        return conversationRepository.save(
            ConversationEntity(
                topic = topic,
                additionalContext = additionalContext,
                language = language,
                proficiencyLevel = proficiencyLevel,
                type = type,
                aiTone = tone,
                aiInterlocutorName = aiInterlocutorName,
                aiInterlocutorAvatarId = aiInterlocutorAvatarId,
                userId = userId,
                updatedAt = updatedAt
            )
        ).block()!!
    }
}
