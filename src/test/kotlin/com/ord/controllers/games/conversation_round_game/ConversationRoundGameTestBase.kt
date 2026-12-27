package com.ord.controllers.games.conversation_round_game

import com.ord.config.properties.SessionProperties
import com.ord.controllers.bases.ControllerTestBase
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.security.UserRepository
import com.ord.core.word.models.word.enums.WordType
import com.ord.features.conversation.models.ai_message_tips.enums.PhraseType
import com.ord.features.conversation.models.ai_message_tips.enums.TipRegister
import com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedPhraseTip
import com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedVocabularyTip
import com.ord.features.conversation.models.conversation.ConversationEntity
import com.ord.features.conversation.models.conversation.enums.ConversationTone
import com.ord.features.conversation.models.conversation.enums.ConversationType
import com.ord.features.conversation.models.conversation_ai_message_learning_tips.ConversationAIMessageLearningTipsEntity
import com.ord.features.conversation.models.conversation_message.ConversationMessageEntity
import com.ord.features.conversation.models.conversation_message.enums.ConversationMessageSender
import com.ord.features.conversation.models.conversation_user_message_analysis.ConversationUserMessageAnalysisEntity
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageErrorType
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageMistakeSeverity
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageMistake
import com.ord.features.game.model.ongoing_game.OngoingGameMapper
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.repositories.OngoingGameRepository
import com.ord.features.game.variants.conversation_round.dto.api_requests.CheckConversationRoundAnswerRequest
import com.ord.features.game.variants.conversation_round.dto.api_requests.StartConversationRoundRequest
import com.ord.features.game.variants.conversation_round.dto.api_responses.StartedConversationRoundResponse
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import com.ord.testconfig.PendingAiProviderUsageSaves
import com.ord.testing_utils.api.clients.games.ConversationRoundGameAPIClient
import com.ord.testing_utils.dto.MockedAuthenticatedUser
import io.kotest.matchers.shouldBe
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors

/** Seeds finished conversations with stored analyses and tips, so a round can start without earlier AI calls. */
abstract class ConversationRoundGameTestBase(
    protected val repositories: ConversationRoundTestRepositories,
    protected val ongoingGameRepository: OngoingGameRepository,
    protected val ongoingGameMapper: OngoingGameMapper,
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
    protected val apiClient = ConversationRoundGameAPIClient(webClient)

    object TestData {
        const val USER_MESSAGE = "Yesterday I go to the park with my sister. We was very happy there. I like walking in the forest."
        const val AI_FAILURE_USER_MESSAGE =
            "Yesterday I go to the park with my sister. We was very happy there. I like stub-ai-failure walks a lot."
        const val AI_MESSAGE = "That sounds lovely! Nature helps people unwind. A picnic is a nice way to break the ice."

        val MISTAKES = setOf(
            mistake(phrase = "I go", correctForm = "I went"),
            mistake(phrase = "We was", correctForm = "We were")
        )
        val VOCABULARY_TIPS = setOf(
            vocabularyTip(
                word = "unwind",
                definition = "to relax after a stressful time",
                exampleSentences = listOf("She likes to **unwind** with a good book.")
            )
        )
        val PHRASE_TIPS = setOf(
            phraseTip(
                phrase = "break the ice",
                meaning = "to make people feel more comfortable when they meet",
                exampleSentences = listOf("He told a joke to **break the ice** at the meeting.")
            )
        )

        fun mistake(phrase: String, correctForm: String) = ConversationMessageMistake(
            phrase = phrase,
            correctForm = correctForm,
            severity = ConversationMessageMistakeSeverity.MODERATE,
            errorType = ConversationMessageErrorType.GRAMMAR,
            explanation = "The wrong form of the verb."
        )

        fun vocabularyTip(word: String, definition: String, exampleSentences: List<String>) = AnnotatedVocabularyTip(
            word = word,
            definition = definition,
            usageNote = "Everyday language",
            wordType = WordType.VERB,
            exampleSentences = exampleSentences,
            register = TipRegister.NEUTRAL,
            nativeLanguageEquivalent = ""
        )

        fun phraseTip(phrase: String, meaning: String, exampleSentences: List<String>) = AnnotatedPhraseTip(
            phrase = phrase,
            phraseType = PhraseType.IDIOMATIC,
            meaning = meaning,
            exampleSentences = exampleSentences,
            register = TipRegister.NEUTRAL,
            nativeLanguageEquivalent = ""
        )
    }

    protected fun seedConversation(
        userId: UUID,
        userMessage: String = TestData.USER_MESSAGE,
        mistakes: Set<ConversationMessageMistake> = TestData.MISTAKES,
        vocabularyTips: Set<AnnotatedVocabularyTip> = TestData.VOCABULARY_TIPS,
        phraseTips: Set<AnnotatedPhraseTip> = TestData.PHRASE_TIPS
    ): UUID {
        val conversationId = repositories.conversations.save(
            ConversationEntity(
                topic = "Weekend",
                language = LanguageName.ENGLISH,
                proficiencyLevel = LanguageProficiencyLevel.B1,
                type = ConversationType.SMALL_TALK,
                aiTone = ConversationTone.FRIENDLY,
                aiInterlocutorName = "Dr. Smith",
                aiInterlocutorAvatarId = "AVATAR_ALPHA",
                userId = userId
            )
        ).block()!!.id!!

        repositories.analyses.save(
            ConversationUserMessageAnalysisEntity(
                isSabotage = false,
                tutorComment = "Nice story.",
                correctedMessage = null,
                grammar = 6,
                vocabulary = 6,
                naturalness = 6,
                coherenceWithContext = 9,
                mistakes = repositories.analysisMapper.serializeMistakes(mistakes),
                strengths = repositories.analysisMapper.serializeStrengths(emptySet()),
                suggestions = repositories.analysisMapper.serializeSuggestions(emptySet()),
                messageId = seedMessage(conversationId, ConversationMessageSender.USER, userMessage, order = 1)
            )
        ).block()

        repositories.learningTips.save(
            ConversationAIMessageLearningTipsEntity(
                grammarTips = repositories.learningTipsMapper.serializeGrammarTips(emptySet()),
                vocabularyTips = repositories.learningTipsMapper.serializeVocabularyTips(vocabularyTips),
                phraseTips = repositories.learningTipsMapper.serializePhraseTips(phraseTips),
                messageId = seedMessage(conversationId, ConversationMessageSender.AI, TestData.AI_MESSAGE, order = 2)
            )
        ).block()

        return conversationId
    }

    private fun seedMessage(conversationId: UUID, sender: ConversationMessageSender, content: String, order: Int): UUID =
        repositories.messages.save(
            ConversationMessageEntity(
                content = content,
                messageOrder = order,
                sender = sender,
                conversationId = conversationId
            )
        ).block()!!.id!!

    protected fun start(
        user: MockedAuthenticatedUser?,
        conversationId: UUID,
        completed: Set<String> = emptySet(),
        missed: Set<String> = emptySet()
    ) = apiClient.startRound(
        body = StartConversationRoundRequest(
            conversationId = conversationId,
            completedCardKeys = completed,
            missedCardKeys = missed
        ),
        user = user
    )

    protected fun startedRound(
        user: MockedAuthenticatedUser,
        conversationId: UUID = seedConversation(user.userInfo.id),
        completed: Set<String> = emptySet(),
        missed: Set<String> = emptySet()
    ): StartedConversationRoundResponse {
        val response = start(user, conversationId, completed, missed)
        response.status shouldBe HttpStatus.OK
        return response.body!!
    }

    protected fun check(user: MockedAuthenticatedUser?, gameId: UUID, cardId: UUID, answer: String) =
        apiClient.checkAnswer(
            body = CheckConversationRoundAnswerRequest(gameId = gameId, cardId = cardId, answer = answer),
            user = user
        )

    protected fun storedCards(gameId: UUID): List<ConversationRoundStoredCard> =
        ongoingGameMapper.toConversationRoundDTO(ongoingGameRepository.findById(gameId).block()!!).properAnswers.cards

    protected fun storedCard(gameId: UUID, type: ConversationRoundCardType): ConversationRoundStoredCard =
        storedCards(gameId).first { it.type == type }

    protected fun <T> inParallel(times: Int, call: (index: Int) -> T): List<T> {
        val executor = Executors.newFixedThreadPool(times)

        return try {
            List(times) { index -> CompletableFuture.supplyAsync({ call(index) }, executor) }.map { it.get() }
        } finally {
            executor.shutdown()
        }
    }

    protected fun countAiCalls(userId: UUID, operationType: String): Int {
        assertAiProviderUsageLogCreated(userId, operationType)
        PendingAiProviderUsageSaves.awaitNoneInFlight(userId)

        return aiProviderUsageRepository.findAllByUserId(userId).collectList().block()!!
            .count { it.operationType == operationType }
    }
}
