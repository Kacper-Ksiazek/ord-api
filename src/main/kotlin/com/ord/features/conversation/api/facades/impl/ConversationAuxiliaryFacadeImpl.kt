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
import com.ord.features.conversation.services.InterlocutorAvatarSelectionInput
import com.ord.features.conversation.services.AIInterlocutorFallbackNamePicker
import com.ord.features.conversation.services.AIInterlocutorGenerationSessionStore
import com.ord.features.conversation.services.AIInterlocutorNameValidator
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
    private val interlocutorGenerationSessionStore: AIInterlocutorGenerationSessionStore,
) : ConversationAuxiliaryFacade {
    private val logger = LoggerFactory.getLogger(ConversationAuxiliaryFacadeImpl::class.java)

    companion object {
        private const val MAX_INTERLOCUTOR_NAME_ATTEMPTS = 3
    }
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

                val generationSessionKey = interlocutorGenerationSessionStore.generationSessionKey(
                    userId = userId,
                    request = body,
                )

                val sessionAvatars = interlocutorGenerationSessionStore
                    .avatarsShownInSession(generationSessionKey)
                val strictlyBlocked = InterlocutorAvatarSelectionInput.strictBlockedAvatarIds(
                    sessionAvatars = sessionAvatars,
                    excludeAvatarIds = body.excludeAvatarIds,
                )
                val recentOrder = InterlocutorAvatarSelectionInput.recentAvatarOrderMostRecentFirst(
                    body = body,
                    persistedConversationAvatarIds = recentConversationsFromDB.map { it.avatarId },
                )

                val selectedAvatar = AIInterlocutorAvatarSelector.selectAvatar(
                    strictlyBlockedAvatarIds = strictlyBlocked,
                    recentAvatarOrderMostRecentFirst = recentOrder,
                )
                // Reserve avatar before the LLM call so a fast regenerate sees it in-session
                // (doOnNext/map after OpenAI was too late — avatarsShownInSession stayed empty mid-flight).
                interlocutorGenerationSessionStore.rememberAvatar(
                    sessionKey = generationSessionKey,
                    avatarId = selectedAvatar.id,
                )

                val recentFullNames = buildList {
                    body.recentInterlocutors?.forEach { add(it.name) }
                    recentConversationsFromDB.forEach { add(it.name) }
                }

                fun generateNameAttempt(attempt: Int): Mono<GeneratedAIInterlocutorData> {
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
                            "nameGenerationAttempt" to attempt.toString(),
                        )
                    )

                    return openAIStreamClientService
                        .makeRequest(
                            prompt = prompt.toString(),
                            aiResponseType = object : TypeReference<OpenAIGeneratedAIInterlocutor>() {},
                            userId = userId,
                            gptTokensUsageLogKey = AiProviderUsageOperationType.Conversation.GENERATE_INTERLOCUTOR,
                            structuredOutput = prompt.variant.structuredOutput,
                            validateResponseBody = { openAIResponse ->
                                openAIResponse?.name?.trim().orEmpty().isNotBlank()
                            }
                        )
                        .flatMap { openAIResponse ->
                            val name = openAIResponse.name.trim()
                            if (AIInterlocutorNameValidator.isAcceptable(name, recentFullNames)) {
                                Mono.just(
                                    GeneratedAIInterlocutorData(
                                        name = name,
                                        avatarId = selectedAvatar,
                                    )
                                )
                            } else if (attempt < MAX_INTERLOCUTOR_NAME_ATTEMPTS) {
                                logger.warn(
                                    "AI interlocutor name '{}' duplicates recent names for avatar {}. Retrying (attempt {}).",
                                    name,
                                    selectedAvatar.id,
                                    attempt + 1,
                                )
                                generateNameAttempt(attempt + 1)
                            } else {
                                val fallback = AIInterlocutorFallbackNamePicker.pick(
                                    gender = selectedAvatar.gender,
                                    recentNames = recentFullNames,
                                )
                                logger.warn(
                                    "Using fallback interlocutor name '{}' after duplicate LLM names for avatar {}.",
                                    fallback,
                                    selectedAvatar.id,
                                )
                                Mono.just(
                                    GeneratedAIInterlocutorData(
                                        name = fallback,
                                        avatarId = selectedAvatar,
                                    )
                                )
                            }
                        }
                }

                generateNameAttempt(attempt = 1)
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