package com.ord.core.ai_provider_usage.models

/**
 * Stable operation keys for AI provider usage logging, organized by feature.
 */
object AiProviderUsageOperationType {

    object Conversation {
        const val INITIALIZE = "CONVERSATION_INITIALIZE"
        const val AI_RESPONSE = "CONVERSATION_AI_RESPONSE"
        const val REVIEW_USER_MESSAGE = "CONVERSATION_REVIEW_USER_MESSAGE"
        const val GENERATE_AI_MESSAGE_LEARNING_TIPS = "CONVERSATION_GENERATE_AI_MESSAGE_LEARNING_TIPS"
        const val SUGGEST_TOPICS = "CONVERSATION_SUGGEST_TOPICS"
        const val GENERATE_INTERLOCUTOR = "CONVERSATION_GENERATE_INTERLOCUTOR"
        const val SUGGEST_REPLIES = "CONVERSATION_SUGGEST_REPLIES"
        const val REVIEW_PRACTICE_ANSWER = "CONVERSATION_REVIEW_PRACTICE_ANSWER"
        const val FIND_USED_PHRASES = "CONVERSATION_FIND_USED_PHRASES"
    }

    object AIExplainer {
        const val EXPLAIN_PHRASE = "AI_EXPLAINER_EXPLAIN_PHRASE"

        /** Tab completion in the explain input. Not usage-tracked (marginal cost); key only identifies the operation and stub fixture. */
        const val AUTOCOMPLETE = "AI_EXPLAINER_AUTOCOMPLETE"

        /** Rewrites what the learner typed into a clearer request before it is sent. */
        const val ENHANCE_PROMPT = "AI_EXPLAINER_ENHANCE_PROMPT"

        /** Classifies a finished explanation and ranks refine actions. Not usage-tracked (marginal cost). */
        const val SUGGEST_ACTIONS = "AI_EXPLAINER_SUGGEST_ACTIONS"

        object FollowUp {
            const val COMMON_MISTAKES = "AI_EXPLAINER_FOLLOW_UP_COMMON_MISTAKES"
            const val IN_MY_LANGUAGE = "AI_EXPLAINER_FOLLOW_UP_IN_MY_LANGUAGE"
            const val USED_WITH = "AI_EXPLAINER_FOLLOW_UP_USED_WITH"
            const val SIMPLER = "AI_EXPLAINER_FOLLOW_UP_SIMPLER"
            const val MORE_EXAMPLES = "AI_EXPLAINER_FOLLOW_UP_MORE_EXAMPLES"
            const val SIMILAR_EXPRESSIONS = "AI_EXPLAINER_FOLLOW_UP_SIMILAR_EXPRESSIONS"
        }
    }

    object Words {
        const val GENERATE_MANUAL = "WORDS_GENERATE_MANUAL"
        const val SUGGEST_VOCABULARY = "WORDS_SUGGEST_VOCABULARY"
        const val FILL_GAPS = "WORDS_FILL_GAPS"
    }

    object Game {
        object Generate {
            const val SENTENCES_WRITING = "GAME_GENERATE_SENTENCES_WRITING"
            const val WORDS_TYPING = "GAME_GENERATE_WORDS_TYPING"
            const val CROSSWORD = "GAME_GENERATE_CROSSWORD"
            const val CONVERSATION_ROUND = "GAME_GENERATE_CONVERSATION_ROUND"

            fun createKey(gameTypeName: String): String = "GAME_GENERATE_$gameTypeName"
        }

        object Review {
            const val SENTENCES_WRITING = "GAME_REVIEW_SENTENCES_WRITING"
            const val CONVERSATION_ROUND = "GAME_REVIEW_CONVERSATION_ROUND"

            fun createKey(gameTypeName: String): String = "GAME_REVIEW_$gameTypeName"
        }
    }

    object Tts {
        const val SPEAK = "TTS_SPEAK"
    }
}
