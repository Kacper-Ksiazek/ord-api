package com.ord.stubs.ai

import com.ord.core.ai_provider_usage.models.AiProviderUsageOperationType

data class AIFixtureEntry(
    val operationKey: String,
    val type: AIFixtureType,
    val resourcePath: String,
    val isDynamic: Boolean = false,
)

class AIFixtureRegistry {
    private val entries: Map<String, AIFixtureEntry> = listOf(
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.INITIALIZE,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_INITIALIZE.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.AI_RESPONSE,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_AI_RESPONSE.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.REVIEW_USER_MESSAGE,
            type = AIFixtureType.STRUCTURED,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_REVIEW_USER_MESSAGE.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.GENERATE_AI_MESSAGE_LEARNING_TIPS,
            type = AIFixtureType.STRUCTURED,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_GENERATE_AI_MESSAGE_LEARNING_TIPS.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.SUGGEST_TOPICS,
            type = AIFixtureType.ARRAY_STREAM,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_SUGGEST_TOPICS.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.GENERATE_INTERLOCUTOR,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_GENERATE_INTERLOCUTOR.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.SUGGEST_REPLIES,
            type = AIFixtureType.STRUCTURED,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_SUGGEST_REPLIES.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.REVIEW_PRACTICE_ANSWER,
            type = AIFixtureType.STRUCTURED,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_REVIEW_PRACTICE_ANSWER.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Conversation.FIND_USED_PHRASES,
            type = AIFixtureType.STRUCTURED,
            resourcePath = "stubs/ai/openai/conversation/CONVERSATION_FIND_USED_PHRASES.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.EXPLAIN_PHRASE,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_EXPLAIN_PHRASE.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.FollowUp.SIMPLER,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_FOLLOW_UP_SIMPLER.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.FollowUp.MORE_EXAMPLES,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_FOLLOW_UP_MORE_EXAMPLES.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.FollowUp.SIMILAR_EXPRESSIONS,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_FOLLOW_UP_SIMILAR_EXPRESSIONS.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.FollowUp.COMMON_MISTAKES,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_FOLLOW_UP_COMMON_MISTAKES.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.FollowUp.IN_MY_LANGUAGE,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_FOLLOW_UP_IN_MY_LANGUAGE.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.FollowUp.USED_WITH,
            type = AIFixtureType.STRING_STREAM,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_FOLLOW_UP_USED_WITH.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.SUGGEST_ACTIONS,
            type = AIFixtureType.STRUCTURED,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_SUGGEST_ACTIONS.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.ENHANCE_PROMPT,
            type = AIFixtureType.STRUCTURED,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_ENHANCE_PROMPT.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.AIExplainer.AUTOCOMPLETE,
            type = AIFixtureType.STRUCTURED,
            resourcePath = "stubs/ai/openai/ai_explainer/AI_EXPLAINER_AUTOCOMPLETE.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Words.SUGGEST_VOCABULARY,
            type = AIFixtureType.ARRAY_STREAM,
            isDynamic = true,
            resourcePath = "stubs/ai/openai/words/WORDS_SUGGEST_VOCABULARY.stream.json",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Words.GENERATE_MANUAL,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Words.FILL_GAPS,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Game.Generate.CONVERSATION_ROUND,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Game.Review.CONVERSATION_ROUND,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Game.Generate.CROSSWORD,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Game.Generate.WORDS_TYPING,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Game.Generate.SENTENCES_WRITING,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "",
        ),
        AIFixtureEntry(
            operationKey = AiProviderUsageOperationType.Game.Review.SENTENCES_WRITING,
            type = AIFixtureType.STRUCTURED,
            isDynamic = true,
            resourcePath = "",
        ),
    ).associateBy { it.operationKey }

    fun get(operationKey: String): AIFixtureEntry =
        entries[operationKey]
            ?: error("No AI fixture registered for operation key: $operationKey")

    fun isRegistered(operationKey: String): Boolean = operationKey in entries
}
