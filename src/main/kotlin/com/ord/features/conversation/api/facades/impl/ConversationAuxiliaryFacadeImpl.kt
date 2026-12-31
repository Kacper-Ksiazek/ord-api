package com.ord.features.conversation.api.facades.impl
import com.ord.shared.utils.OrdJsonMapper

import tools.jackson.core.json.JsonReadFeature
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.json.JsonMapper
import com.ord.core.ai_provider.dto.helpers.StreamSimpleItem
import com.ord.core.ai_provider.services.OpenAIAPIClientService
import com.ord.core.ai_provider_usage.models.AiProviderUsageOperationType
import com.ord.core.ai_provider_usage.services.AiProviderUsageService
import com.ord.core.langugae_proficiency.service.LanguageProficiencyService
import org.slf4j.LoggerFactory
import com.ord.features.conversation.api.facades.ConversationAuxiliaryFacade
import com.ord.features.conversation.api.facades.helpers.ai_responses.GeneratedAIInterlocutorData
import com.ord.features.conversation.api.facades.helpers.ai_responses.openai.OpenAIGeneratedAIInterlocutor
import com.ord.features.conversation.api.requests.GenerateAIInterlocutorDataRequest
import com.ord.features.conversation.api.requests.SuggestConversationTopicRequest
import com.ord.features.conversation.models.conversation.enums.ConversationAIBotAvatar
import com.ord.features.conversation.services.AIInterlocutorAvatarSelector
import com.ord.features.conversation.services.ConversationService
import com.ord.shared.prompts.AvailablePrompts
import com.ord.shared.prompts.Prompt
import com.ord.shared.prompts.toParamString
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.util.*

@Service
class ConversationAuxiliaryFacadeImpl(
    private val conversationService: ConversationService,
    private val openAIStreamClientService: OpenAIAPIClientService,
    private val languageProficiencyService: LanguageProficiencyService,
    private val aiProviderUsageService: AiProviderUsageService,
) : ConversationAuxiliaryFacade {
    private val logger = LoggerFactory.getLogger(ConversationAuxiliaryFacadeImpl::class.java)
    private val objectMapper: JsonMapper = OrdJsonMapper.instance.rebuild()
        .enable(JsonReadFeature.ALLOW_SINGLE_QUOTES)
        .build()

    override fun suggestTopics(
        userId: UUID,
        body: SuggestConversationTopicRequest
    ): Flux<String> {
        return languageProficiencyService
            .findUserProficiencyInLanguageOrThrow(userId, body.language)
            .zipWith(
                conversationService.findRecentTopics(
                    userId = userId,
                    language = body.language,
                    limit = 10,
                    type = body.conversationType
                ).collectList()
            )
            .flatMapMany { tuple ->
                val languageProficiency = tuple.t1
                val recentTopicsFromDB = tuple.t2

                // Combine DB topics with frontend-provided excluded topics
                val allTopicsToExclude = buildSet {
                    addAll(recentTopicsFromDB)
                    body.excludeTopics?.let { addAll(it) }
                }.toList()

                val prompt = Prompt(
                    variant = AvailablePrompts.CONVERSATION_SUGGEST_TOPIC,
                    params = mapOf(
                        "language" to body.language.toString(),
                        "level" to languageProficiency.level.toString(),
                        "clue" to (body.clueFromUser ?: "NONE"),
                        "type" to body.conversationType.toString(),
                        "typeExplanation" to body.conversationType.contextForAI,
                        "examples" to body.conversationType.examplesForAI.toParamString(tabulated = true),
                        "topicsToExclude" to allTopicsToExclude.toParamString(tabulated = true),
                        "separator" to OpenAIAPIClientService.STREAMING_CONTENT_SEPARATOR
                    )
                )

                openAIStreamClientService
                    .openStructuredArrayStream(
                        prompt = prompt.toString(),
                        streamedItemType = object : TypeReference<StreamSimpleItem>() {},
                        userId = userId,
                        gptTokensUsageLogKey = AiProviderUsageOperationType.Conversation.SUGGEST_TOPICS
                    )
            }
    }

    override fun generateAIInterlocutorData(
        userId: UUID,
        body: GenerateAIInterlocutorDataRequest
    ): Mono<GeneratedAIInterlocutorData> {
        return languageProficiencyService
            .findUserProficiencyInLanguageOrThrow(userId, body.language)
            .zipWith(
                conversationService.findRecentConversationsInfo(
                    userId = userId,
                    language = body.language,
                    limit = 10,
                    type = body.conversationType
                ).collectList()
            )
            .flatMap { tuple ->
                val languageProficiency = tuple.t1
                val recentConversationsFromDB = tuple.t2

                val allRecentInterlocutors: List<String> = buildList {
                    body.recentInterlocutors?.forEach { interlocutor ->
                        add(Pair(interlocutor.name, interlocutor.avatarId))
                    }
                    recentConversationsFromDB.forEach { conv ->
                        add(Pair(conv.name, conv.avatarId))
                    }
                }.map {
                    "- ${it.first} (Avatar: ${it.second})"
                }

                val formattedRecentInterlocutors = if (allRecentInterlocutors.isEmpty()) {
                    "NONE"
                } else {
                    allRecentInterlocutors.joinToString(separator = "\n")
                }

                val recentAvatarIds = buildSet {
                    body.recentInterlocutors?.forEach { add(it.avatarId) }
                    recentConversationsFromDB.forEach { add(it.avatarId) }
                }

                val selectedAvatar = AIInterlocutorAvatarSelector.selectAvatar(recentAvatarIds)

                val prompt = Prompt(
                    variant = AvailablePrompts.CONVERSATION_GENERATE_AI_INTERLOCUTOR,
                    params = mapOf(
                        "language" to body.language.toString(),
                        "level" to languageProficiency.level.toString(),
                        "topic" to body.topic,
                        "type" to body.conversationType.toString(),
                        "typeExplanation" to body.conversationType.contextForAI,
                        "additionalContext" to (body.additionalContext ?: "NONE"),
                        "recentInterlocutors" to formattedRecentInterlocutors,
                        "selectedAvatarId" to selectedAvatar.id,
                        "selectedAvatarGender" to selectedAvatar.gender.toString(),
                        "selectedAvatarDescription" to selectedAvatar.description,
                    )
                )

                openAIStreamClientService
                    .makeRequest(
                        prompt = prompt.toString(),
                        aiResponseType = object : TypeReference<OpenAIGeneratedAIInterlocutor>() {},
                        userId = userId,
                        gptTokensUsageLogKey = AiProviderUsageOperationType.Conversation.GENERATE_INTERLOCUTOR,
                        structuredOutput = prompt.variant.structuredOutput,
                        validateResponseBody = { openAIResponse ->
                            val name = openAIResponse?.name?.trim().orEmpty()
                            if (name.isBlank()) {
                                logger.warn(
                                    "AI interlocutor response had blank name for avatar {}. Triggering retry.",
                                    selectedAvatar.id,
                                )
                                false
                            } else {
                                true
                            }
                        }
                    )
                    .map { openAIResponse ->
                        GeneratedAIInterlocutorData(
                            name = openAIResponse.name.trim(),
                            avatarId = selectedAvatar,
                        )
                    }
                    .onErrorResume { error ->
                        // Final fallback: if all retries fail, return a default interlocutor
                        // This prevents 500 errors while alerting us to the issue
                        logger.error(
                            "All retry attempts exhausted for AI interlocutor generation. " +
                            "Falling back to default. Topic: '{}', Error: {}",
                            body.topic,
                            error.message,
                            error
                        )
                        Mono.just(
                            GeneratedAIInterlocutorData(
                                name = "AI Assistant",
                                avatarId = ConversationAIBotAvatar.AVATAR_DEFAULT
                            )
                        )
                    }
            }
    }
}