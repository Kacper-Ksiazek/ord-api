package com.ord.shared.prompts

import com.ord.shared.prompts.structured_outputs.base.StructuredOutputTemplate
import com.ord.shared.prompts.structured_outputs.features.ai_explainer.aiExplainerAutocompleteSchema
import com.ord.shared.prompts.structured_outputs.features.ai_explainer.aiExplainerEnhancePromptSchema
import com.ord.shared.prompts.structured_outputs.features.ai_explainer.aiExplainerSuggestActionsSchema
import com.ord.shared.prompts.structured_outputs.features.conversation.aiMessageLearningTipsSchema
import com.ord.shared.prompts.structured_outputs.features.conversation.generatedAIInterlocutorNameSchema
import com.ord.shared.prompts.structured_outputs.features.conversation.reviewedPracticeAnswerSchema
import com.ord.shared.prompts.structured_outputs.features.conversation.reviewedUserConversationMessageSchema
import com.ord.shared.prompts.structured_outputs.features.conversation.suggestedConversationRepliesSchema
import com.ord.shared.prompts.structured_outputs.features.conversation.usedPhrasesSchema
import com.ord.shared.prompts.structured_outputs.features.games.conversationRoundGenerateSchema
import com.ord.shared.prompts.structured_outputs.features.games.conversationRoundReviewSchema
import com.ord.shared.prompts.structured_outputs.features.games.crosswordGenerateSchema
import com.ord.shared.prompts.structured_outputs.features.games.sentencesWritingGenerateSchema
import com.ord.shared.prompts.structured_outputs.features.games.sentencesWritingReviewSchema
import com.ord.shared.prompts.structured_outputs.features.games.wordsTypingGenerateSchema
import com.ord.shared.prompts.structured_outputs.features.words.generatedWordManualSchema
import com.ord.shared.prompts.structured_outputs.features.words.wordFillGapsSchema

enum class AvailablePrompts(
    val resourcePath: String,
    val structuredOutput: StructuredOutputTemplate? = null,
) {
    CONVERSATION_SUGGEST_TOPIC(resourcePath = "conversation/suggest_conversation_topic.md"),
    CONVERSATION_GENERATE_AI_INTERLOCUTOR(
        resourcePath = "conversation/generate_ai_interlocutor.md",
        structuredOutput = generatedAIInterlocutorNameSchema
    ),

    CONVERSATION_REQUEST_AI_RESPONSE(resourcePath = "conversation/respond_in_conversation.md"),
    CONVERSATION_INITIALIZE(resourcePath = "conversation/initialize_conversation.md"),
    CONVERSATION_REVIEW_USER_RESPONSE(
        resourcePath = "conversation/review_user_message_in_conversation.md",
        structuredOutput = reviewedUserConversationMessageSchema
    ),
    CONVERSATION_GENERATE_AI_MESSAGE_LEARNING_TIPS(
        resourcePath = "conversation/generate_ai_message_learning_tips.md",
        structuredOutput = aiMessageLearningTipsSchema
    ),
    CONVERSATION_SUGGEST_REPLIES(
        resourcePath = "conversation/suggest_replies.md",
        structuredOutput = suggestedConversationRepliesSchema
    ),
    CONVERSATION_REVIEW_PRACTICE_ANSWER(
        resourcePath = "conversation/review_practice_answer.md",
        structuredOutput = reviewedPracticeAnswerSchema
    ),
    CONVERSATION_FIND_USED_PHRASES(
        resourcePath = "conversation/find_used_phrases.md",
        structuredOutput = usedPhrasesSchema
    ),

    GAMES_GENERATE_CROSSWORD(
        resourcePath = "games/generate_crossword_game.md",
        structuredOutput = crosswordGenerateSchema
    ),
    GAMES_GENERATE_WORDS_TYPING(
        resourcePath = "games/generate_words_typing_game.md",
        structuredOutput = wordsTypingGenerateSchema
    ),
    GAMES_GENERATE_SENTENCES_WRITING(
        resourcePath = "games/generate_sentences_writing_game.md",
        structuredOutput = sentencesWritingGenerateSchema
    ),
    GAMES_REVIEW_SENTENCES_WRITING(
        resourcePath = "games/review_sentences_writing_game.md",
        structuredOutput = sentencesWritingReviewSchema
    ),
    GAMES_GENERATE_CONVERSATION_ROUND(
        resourcePath = "games/generate_conversation_round.md",
        structuredOutput = conversationRoundGenerateSchema
    ),
    GAMES_REVIEW_CONVERSATION_ROUND(
        resourcePath = "games/review_conversation_round_answer.md",
        structuredOutput = conversationRoundReviewSchema
    ),

    WORDS_GENERATE_MANUAL(
        resourcePath = "words/generate_word_manual.md",
        structuredOutput = generatedWordManualSchema
    ),
    WORDS_SUGGEST_VOCABULARY(resourcePath = "words/suggest_vocabulary.md"),
    WORDS_EXPLAIN(resourcePath = "words/explain_word.md"),

    AI_EXPLAINER_FOLLOW_UP_SIMPLER(resourcePath = "ai_explainer/follow_up_simpler.md"),
    AI_EXPLAINER_FOLLOW_UP_MORE_EXAMPLES(resourcePath = "ai_explainer/follow_up_more_examples.md"),
    AI_EXPLAINER_FOLLOW_UP_SIMILAR_EXPRESSIONS(resourcePath = "ai_explainer/follow_up_similar_expressions.md"),
    AI_EXPLAINER_FOLLOW_UP_COMMON_MISTAKES(resourcePath = "ai_explainer/follow_up_common_mistakes.md"),
    AI_EXPLAINER_FOLLOW_UP_IN_MY_LANGUAGE(resourcePath = "ai_explainer/follow_up_in_my_language.md"),
    AI_EXPLAINER_FOLLOW_UP_USED_WITH(resourcePath = "ai_explainer/follow_up_used_with.md"),
    AI_EXPLAINER_ENHANCE_PROMPT(
        resourcePath = "ai_explainer/enhance_prompt.md",
        structuredOutput = aiExplainerEnhancePromptSchema,
    ),
    AI_EXPLAINER_SUGGEST_ACTIONS(
        resourcePath = "ai_explainer/suggest_actions.md",
        structuredOutput = aiExplainerSuggestActionsSchema,
    ),
    AI_EXPLAINER_AUTOCOMPLETE(
        resourcePath = "ai_explainer/autocomplete.md",
        structuredOutput = aiExplainerAutocompleteSchema,
    ),

    WORDS_FILL_GAPS(
        resourcePath = "words/fill_gaps.md",
        structuredOutput = wordFillGapsSchema,
    ),
}