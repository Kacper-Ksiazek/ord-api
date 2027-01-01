package com.ord.stubs.ai

import tools.jackson.core.type.TypeReference
import com.ord.core.ai_provider_usage.models.AiProviderUsageOperationType
import com.ord.core.word.api.ai.responses.openai.OpenAIGeneratedWordManual
import com.ord.core.word.api.ai.responses.openai.OpenAIGrammar
import com.ord.core.word.api.ai.responses.openai.OpenAIPronunciation
import com.ord.core.word.models.word.enums.WordExtraMark
import com.ord.core.word.models.word.enums.WordType
import com.ord.exceptions.REST.BadGatewayException
import com.ord.features.game.variants.conversation_round.ai.dto.openai.OpenAIConversationRoundCards
import com.ord.features.game.variants.conversation_round.ai.dto.openai.OpenAIConversationRoundReview
import com.ord.features.game.variants.conversation_round.ai.dto.openai.OpenAISameRuleCard
import com.ord.features.game.variants.conversation_round.ai.dto.openai.OpenAISayItBetterCard
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import com.ord.features.game.variants.crossword.ai.dto.openai.OpenAICrossword
import com.ord.features.game.variants.crossword.ai.dto.openai.OpenAICrosswordQuestion
import com.ord.features.game.variants.sentences_writing.ai.dto.generate.openai.OpenAISentencesWritingGame
import com.ord.features.game.variants.sentences_writing.ai.dto.generate.openai.OpenAIWordTopic
import com.ord.features.game.variants.sentences_writing.ai.dto.review.openai.OpenAIReviewedSingleTopic
import com.ord.features.game.variants.sentences_writing.ai.dto.review.openai.OpenAIScoringCriteria
import com.ord.features.game.variants.sentences_writing.ai.dto.review.openai.OpenAISentencesWritingEvaluationCriteria
import com.ord.features.game.variants.sentences_writing.ai.dto.review.openai.OpenAISentencesWritingReview
import com.ord.features.game.variants.words_typing.ai.dto.openai.OpenAIWordPair
import com.ord.features.game.variants.words_typing.ai.dto.openai.OpenAIWordsTyping
import com.ord.features.conversation.api.facades.helpers.ai_responses.openai.OpenAIGeneratedAIInterlocutor
import com.ord.core.word.api.ai.responses.openai.OpenAIWordFillGapsBatch
import com.ord.core.word.api.ai.responses.openai.OpenAIWordFillGapsItem
import com.ord.stubs.ai.dto.ArrayStreamFixture

class AIFixtureDynamicBuilder(
    private val fixtureLoader: AIFixtureLoader,
) {
    companion object {
        const val AI_FAILURE_MARKER = "stub-ai-failure"
    }

    fun buildArrayStream(operationKey: String, prompt: String): ArrayStreamFixture? {
        if (!AIFixtureRegistryDynamicKeys.isDynamic(operationKey)) return null

        return when (operationKey) {
            AiProviderUsageOperationType.Words.SUGGEST_VOCABULARY ->
                buildSuggestVocabulary(prompt)

            else -> null
        }
    }

    fun buildStructured(
        operationKey: String,
        prompt: String,
        typeReference: TypeReference<*>,
    ): Any? {
        if (!AIFixtureRegistryDynamicKeys.isDynamic(operationKey)) return null

        return when (operationKey) {
            AiProviderUsageOperationType.Words.GENERATE_MANUAL ->
                buildWordManual(prompt)

            AiProviderUsageOperationType.Words.FILL_GAPS ->
                buildWordFillGaps(prompt)

            AiProviderUsageOperationType.Game.Generate.CROSSWORD ->
                buildCrossword(prompt)

            AiProviderUsageOperationType.Game.Generate.WORDS_TYPING ->
                buildWordsTyping(prompt)

            AiProviderUsageOperationType.Game.Generate.SENTENCES_WRITING ->
                buildSentencesWriting(prompt)

            AiProviderUsageOperationType.Game.Review.SENTENCES_WRITING ->
                buildSentencesWritingReview(prompt)

            AiProviderUsageOperationType.Game.Generate.CONVERSATION_ROUND ->
                buildConversationRound(prompt)

            AiProviderUsageOperationType.Game.Review.CONVERSATION_ROUND ->
                buildConversationRoundReview(prompt)

            AiProviderUsageOperationType.Conversation.GENERATE_INTERLOCUTOR ->
                buildInterlocutorName(prompt)

            else -> null
        }
    }

    private fun buildSuggestVocabulary(prompt: String): ArrayStreamFixture {
        val wordCount = AIPromptParsingUtils.parseWordCount(prompt)
        val blockedWords = (
            AIPromptParsingUtils.parseExistingWords(prompt) +
                AIPromptParsingUtils.parseExcludedWords(prompt)
            ).map { it.lowercase() }.toSet()

        val pool = fixtureLoader.loadArrayStream(AiProviderUsageOperationType.Words.SUGGEST_VOCABULARY).items
        val selectedItems = pool
            .filter { item ->
                val word = item.get("word")?.asString()?.lowercase().orEmpty()
                word.isNotBlank() && word !in blockedWords
            }
            .take(wordCount)

        require(selectedItems.size == wordCount) {
            "Suggest vocabulary stub needs at least $wordCount unblocked words, found ${selectedItems.size}"
        }

        return ArrayStreamFixture(items = selectedItems)
    }

    private fun buildWordManual(prompt: String): OpenAIGeneratedWordManual {
        val word = AIPromptParsingUtils.parseTargetWord(prompt)
            ?: error("Could not parse target word from prompt for WORDS_GENERATE_MANUAL")

        return OpenAIGeneratedWordManual(
            word = word,
            translation = "translation of $word",
            definition = "A clear definition of the word \"$word\" suitable for language learners.",
            type = WordType.NOUN,
            extraMark = "",
            useCases = listOf("Use $word in everyday conversation."),
            exampleSentences = listOf(
                com.ord.core.word.api.ai.responses.openai.OpenAIExampleSentence(
                    context = "General usage",
                    sentence = "Example sentence with $word.",
                    translation = "Example translation.",
                )
            ),
            collocations = emptyList(),
            pronunciation = OpenAIPronunciation(ipa = "", syllables = "", stress = 0),
            grammar = OpenAIGrammar(
                gender = "",
                definiteArticle = "",
                pluralForm = "",
                comparativeForm = "",
                superlativeForm = "",
                irregularForms = emptyMap(),
                conjugations = emptyList(),
            ),
            synonyms = listOf("synonym"),
            antonyms = listOf("antonym"),
            commonMistakes = listOf("Avoid common spelling mistakes."),
            culturalNotes = "",
            learningTips = "Practice using $word in short sentences.",
        )
    }

    private fun buildWordFillGaps(prompt: String): OpenAIWordFillGapsBatch {
        val items = AIPromptParsingUtils.parseFillGapsItems(prompt)
        require(items.isNotEmpty()) { "Could not parse input words from fill-gaps prompt" }

        return OpenAIWordFillGapsBatch(
            items = items.map { item ->
                OpenAIWordFillGapsItem(
                    inputWord = item.sourceWord,
                    word = item.sourceWord,
                    translation = item.translation ?: "translation of ${item.sourceWord}",
                    definition = item.definition
                        ?: "A concise definition for vocabulary practice.",
                    type = item.type ?: resolveWordType(item.sourceWord).name,
                    extraMark = item.extraMark ?: resolveExtraMark(item.sourceWord)?.name ?: "",
                    error = "",
                )
            }
        )
    }

    private fun buildCrossword(prompt: String): OpenAICrossword {
        val words = AIPromptParsingUtils.parseBulletWords(prompt)
        val amount = AIPromptParsingUtils.parseAmountOfQuestions(prompt) ?: words.size
        val selectedWords = words.take(amount)

        require(selectedWords.size == amount) {
            "Crossword stub needs at least $amount words in prompt, found ${selectedWords.size}"
        }

        return OpenAICrossword(
            answer = "PERSEVERANCE",
            answerExplanation = "The act of continuing despite difficulty.",
            questions = selectedWords.mapIndexed { index, word ->
                OpenAICrosswordQuestion(
                    word = word,
                    clue = "Clue for word ${index + 1}: $word",
                )
            },
        )
    }

    private fun buildWordsTyping(prompt: String): OpenAIWordsTyping {
        val words = AIPromptParsingUtils.parseBulletWords(prompt)
        require(words.isNotEmpty()) { "Could not parse words from words typing prompt" }

        return OpenAIWordsTyping(
            wordPairs = words.map { word ->
                OpenAIWordPair(
                    word = word,
                    clue = "Hint for $word",
                )
            }
        )
    }

    private fun buildSentencesWriting(prompt: String): OpenAISentencesWritingGame {
        val words = AIPromptParsingUtils.parseBulletWords(prompt)
        require(words.isNotEmpty()) { "Could not parse words from sentences writing prompt" }

        return OpenAISentencesWritingGame(
            wordTopics = words.map { word ->
                OpenAIWordTopic(
                    word = word,
                    topic = "Write a sentence about $word in a real-life context.",
                )
            }
        )
    }

    private fun buildSentencesWritingReview(prompt: String): OpenAISentencesWritingReview {
        val blocks = AIPromptParsingUtils.parseSentencesWritingAnswerBlocks(prompt)
        val topicIds = blocks.map { it.topicId }.ifEmpty {
            AIPromptParsingUtils.parseTopicIds(prompt)
        }
        require(topicIds.isNotEmpty()) { "Could not parse topic IDs from sentences writing review prompt" }

        return OpenAISentencesWritingReview(
            reviews = topicIds.map { topicId ->
                val block = blocks.firstOrNull { it.topicId == topicId }
                val bug07Nonsense = block?.userAnswer?.contains("flying purple", ignoreCase = true) == true

                if (bug07Nonsense) {
                    OpenAIReviewedSingleTopic(
                        topicId = topicId,
                        evaluationCriteria = OpenAISentencesWritingEvaluationCriteria(
                            fitsTopic = true,
                            vocabulary = OpenAIScoringCriteria(
                                score = 1,
                                comment = "The sentence is incoherent and does not explain what you bought or why you chose it.",
                            ),
                            answerLength = OpenAIScoringCriteria(
                                score = 1,
                                comment = "This is far too short and undeveloped to communicate a complete idea.",
                            ),
                            correctWordUsage = OpenAIScoringCriteria(
                                score = 0,
                                comment = "'Paid-for' is used incorrectly; it needs to describe something that has been paid for.",
                            ),
                        ),
                        suggestedCorrectAnswer = "I bought a new backpack because it was durable, reasonably priced, and large enough to carry everything I need for work.",
                    )
                } else {
                    OpenAIReviewedSingleTopic(
                        topicId = topicId,
                        evaluationCriteria = OpenAISentencesWritingEvaluationCriteria(
                            fitsTopic = true,
                            vocabulary = OpenAIScoringCriteria(score = 8, comment = "Good vocabulary range."),
                            answerLength = OpenAIScoringCriteria(score = 8, comment = "Sufficient length."),
                            correctWordUsage = OpenAIScoringCriteria(score = 8, comment = "Word used correctly."),
                        ),
                        suggestedCorrectAnswer = "",
                    )
                }
            }
        )
    }

    private fun buildConversationRound(prompt: String): OpenAIConversationRoundCards {
        failWhenRequested(prompt)

        return OpenAIConversationRoundCards(
            sayItBetter = OpenAISayItBetterCard(
                sentenceNumber = if (AIPromptParsingUtils.hasConversationRoundSentences(prompt)) 1 else 0,
                betterVersion = "Stub: a richer version of the same thought.",
            ),
            sameRule = OpenAISameRuleCard(
                mistakeNumber = if (AIPromptParsingUtils.hasConversationRoundMistakes(prompt)) 1 else 0,
                rule = "Stub: one line about the rule.",
                situation = "Stub: tell a friend about your morning.",
                exampleAnswer = "Stub: an example sentence that uses the rule.",
            ),
        )
    }

    private fun buildConversationRoundReview(prompt: String): OpenAIConversationRoundReview {
        failWhenRequested(prompt)
        val answer = AIPromptParsingUtils.parseConversationRoundAnswer(prompt)

        return OpenAIConversationRoundReview(
            score = when {
                "stub-incorrect" in answer -> WordAnswerScore.INCORRECT
                "stub-half-correct" in answer -> WordAnswerScore.HALF_CORRECT
                else -> WordAnswerScore.CORRECT
            },
            feedback = "Stub: that works well.",
        )
    }

    private fun buildInterlocutorName(prompt: String): OpenAIGeneratedAIInterlocutor {
        val gender = AIPromptParsingUtils.parseSelectedAvatarGender(prompt)
        val recentNames = AIPromptParsingUtils.parseRecentInterlocutorNames(prompt)
        val pickedGender = when (gender?.uppercase()) {
            "FEMALE" -> com.ord.core.user.model.enums.Gender.FEMALE
            "MALE" -> com.ord.core.user.model.enums.Gender.MALE
            else -> com.ord.core.user.model.enums.Gender.MALE
        }
        // Stub simulates duplicate LLM surnames unless the server retry/fallback path runs — return
        // "Bennett" once when recent is empty to exercise validation in integration tests.
        val duplicateLlmName = when (pickedGender) {
            com.ord.core.user.model.enums.Gender.FEMALE -> "Amara Bennett"
            com.ord.core.user.model.enums.Gender.MALE -> "Oliver Bennett"
        }
        val name = if (
            recentNames.isEmpty() &&
            AIPromptParsingUtils.parseNameGenerationAttempt(prompt) == 1
        ) {
            duplicateLlmName
        } else {
            com.ord.features.conversation.services.AIInterlocutorFallbackNamePicker.pick(
                gender = pickedGender,
                recentNames = recentNames,
                random = kotlin.random.Random(AIPromptParsingUtils.parseSelectedAvatarId(prompt).hashCode()),
            )
        }
        return OpenAIGeneratedAIInterlocutor(name = name)
    }

    /** Lets a test ask for an AI failure through the learner's text. */
    private fun failWhenRequested(prompt: String) {
        if (AI_FAILURE_MARKER in prompt) throw BadGatewayException("Stub AI failure requested by the prompt")
    }

    private fun resolveWordType(word: String): WordType = when (word.lowercase()) {
        "verbose" -> WordType.ADJECTIVE
        "meeting", "library" -> WordType.NOUN
        else -> WordType.NOUN
    }

    private fun resolveExtraMark(word: String): WordExtraMark? = when (word.lowercase()) {
        "dude", "lit" -> WordExtraMark.SLANG
        "verbose" -> WordExtraMark.FORMAL
        else -> null
    }
}

private object AIFixtureRegistryDynamicKeys {
    private val dynamicKeys = setOf(
        AiProviderUsageOperationType.Words.SUGGEST_VOCABULARY,
        AiProviderUsageOperationType.Words.GENERATE_MANUAL,
        AiProviderUsageOperationType.Words.FILL_GAPS,
        AiProviderUsageOperationType.Game.Generate.CROSSWORD,
        AiProviderUsageOperationType.Game.Generate.WORDS_TYPING,
        AiProviderUsageOperationType.Game.Generate.SENTENCES_WRITING,
        AiProviderUsageOperationType.Game.Review.SENTENCES_WRITING,
        AiProviderUsageOperationType.Game.Generate.CONVERSATION_ROUND,
        AiProviderUsageOperationType.Game.Review.CONVERSATION_ROUND,
        AiProviderUsageOperationType.Conversation.GENERATE_INTERLOCUTOR,
    )

    fun isDynamic(operationKey: String): Boolean = operationKey in dynamicKeys
}
