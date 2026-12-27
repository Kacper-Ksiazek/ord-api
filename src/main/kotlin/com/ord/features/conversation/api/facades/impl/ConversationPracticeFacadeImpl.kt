package com.ord.features.conversation.api.facades.impl

import com.ord.core.ai_provider.services.OpenAIAPIClientService
import com.ord.core.ai_provider_usage.models.AiProviderUsageOperationType
import com.ord.core.langugae_proficiency.service.LanguageProficiencyService
import com.ord.exceptions.REST.BadRequestException
import com.ord.features.conversation.api.facades.ConversationPracticeFacade
import com.ord.features.conversation.api.facades.helpers.ai_responses.ReviewedPracticeAnswer
import com.ord.features.conversation.api.facades.helpers.ai_responses.SuggestedConversationReplies
import com.ord.features.conversation.api.facades.helpers.ai_responses.UsedPhrases
import com.ord.features.conversation.api.requests.FindUsedPhrasesRequest
import com.ord.features.conversation.api.requests.ReviewPracticeAnswerRequest
import com.ord.features.conversation.api.requests.SuggestConversationRepliesRequest
import com.ord.features.conversation.models.conversation.ConversationMapper
import com.ord.features.conversation.models.conversation.extensions.convertToPromptParams
import com.ord.features.conversation.services.ConversationService
import com.ord.shared.prompts.AvailablePrompts
import com.ord.shared.prompts.Prompt
import com.ord.shared.prompts.toParamString
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import tools.jackson.core.type.TypeReference
import java.util.UUID

@Service
class ConversationPracticeFacadeImpl(
    private val openAIAPIClientService: OpenAIAPIClientService,
    private val conversationService: ConversationService,
    private val conversationMapper: ConversationMapper,
    private val languageProficiencyService: LanguageProficiencyService,
) : ConversationPracticeFacade {
    companion object {
        private const val SUGGESTED_REPLIES_COUNT = 3
        private const val MAX_PHRASE_LENGTH = 200
    }

    override fun suggestReplies(
        userId: UUID,
        body: SuggestConversationRepliesRequest
    ): Mono<ResponseEntity<SuggestedConversationReplies>> {
        return conversationService
            .findByIdOrFailWithMessages(id = body.conversationId, userId = userId)
            .flatMap { conversation ->
                if (conversation.messages.isEmpty()) {
                    return@flatMap Mono.error(
                        BadRequestException("Conversation with id ${conversation.id} has no messages yet.")
                    )
                }

                languageProficiencyService
                    .findUserProficiencyInLanguageOrThrow(userId = userId, languageName = conversation.language)
                    .flatMap { proficiency ->
                        val prompt = Prompt(
                            variant = AvailablePrompts.CONVERSATION_SUGGEST_REPLIES,
                            params = conversation.convertToPromptParams() + mapOf(
                                "repliesCount" to SUGGESTED_REPLIES_COUNT.toString(),
                                "generativeContentLanguage" to proficiency.generativeContentLanguage.toString(),
                                "serializedConversationHistory" to conversation.messages
                                    .map { message -> "${message.sender}: ${message.content}" }
                                    .toParamString(tabulated = true)
                            )
                        )

                        openAIAPIClientService.makeRequest(
                            prompt = prompt,
                            aiResponseType = object : TypeReference<SuggestedConversationReplies>() {},
                            userId = userId,
                            gptTokensUsageLogKey = AiProviderUsageOperationType.Conversation.SUGGEST_REPLIES,
                            validateResponseBody = { it != null && it.replies.size >= SUGGESTED_REPLIES_COUNT }
                        )
                    }
            }
            .map { suggested ->
                ResponseEntity.ok(suggested.copy(replies = suggested.replies.take(SUGGESTED_REPLIES_COUNT)))
            }
    }

    override fun reviewPracticeAnswer(
        userId: UUID,
        body: ReviewPracticeAnswerRequest
    ): Mono<ResponseEntity<ReviewedPracticeAnswer>> {
        return conversationService
            .findByIdOrFail(body.conversationId, userId)
            .map { conversationMapper.toDTO(it) }
            .flatMap { conversation ->
                languageProficiencyService
                    .findUserProficiencyInLanguageOrThrow(userId = userId, languageName = conversation.language)
                    .flatMap { proficiency ->
                        val prompt = Prompt(
                            variant = AvailablePrompts.CONVERSATION_REVIEW_PRACTICE_ANSWER,
                            params = mapOf(
                                "language" to conversation.language.toString(),
                                "level" to conversation.proficiencyLevel.toString(),
                                "generativeContentLanguage" to proficiency.generativeContentLanguage.toString(),
                                "sentence" to body.sentence,
                                "phrase" to body.phrase,
                                "correctForm" to body.correctForm,
                                "answer" to body.answer
                            )
                        )

                        openAIAPIClientService.makeRequest(
                            prompt = prompt,
                            aiResponseType = object : TypeReference<ReviewedPracticeAnswer>() {},
                            userId = userId,
                            gptTokensUsageLogKey = AiProviderUsageOperationType.Conversation.REVIEW_PRACTICE_ANSWER
                        )
                    }
            }
            .map { ResponseEntity.ok(it) }
    }

    override fun findUsedPhrases(
        userId: UUID,
        body: FindUsedPhrasesRequest
    ): Mono<ResponseEntity<UsedPhrases>> {
        // The app sends the phrases of the stored tips as they are, so an odd one is skipped instead of failing the request
        val phrases = body.phrases.filter { it.isNotBlank() && it.length <= MAX_PHRASE_LENGTH }

        return conversationService
            .findByIdOrFail(body.conversationId, userId)
            .flatMap { conversation ->
                if (phrases.isEmpty()) return@flatMap Mono.just(UsedPhrases(usedPhrases = emptyList()))

                val prompt = Prompt(
                    variant = AvailablePrompts.CONVERSATION_FIND_USED_PHRASES,
                    params = mapOf(
                        "language" to conversation.language.toString(),
                        "message" to body.message,
                        "phrases" to phrases.toParamString(tabulated = true)
                    )
                )

                openAIAPIClientService.makeRequest(
                    prompt = prompt,
                    aiResponseType = object : TypeReference<UsedPhrases>() {},
                    userId = userId,
                    gptTokensUsageLogKey = AiProviderUsageOperationType.Conversation.FIND_USED_PHRASES
                )
            }
            .map { found ->
                // The model may rephrase an item; only phrases that were asked about are returned
                ResponseEntity.ok(UsedPhrases(usedPhrases = phrases.filter { it in found.usedPhrases }))
            }
    }
}
