package com.ord.features.game.variants.sentences_writing.ai

import tools.jackson.core.type.TypeReference
import com.ord.config.GamesConfig
import com.ord.core.ai_provider_usage.models.AiProviderUsageOperationType
import com.ord.core.langugae_proficiency.service.LanguageProficiencyService
import com.ord.features.game.model.ongoing_game.OngoingSentencesWritingGameDTO
import com.ord.features.game.model.ongoing_game.json.SentencesWritingProperAnswers
import com.ord.features.game.variants.sentences_writing.ai.dto.review.openai.OpenAISentencesWritingReview
import com.ord.features.game.variants.sentences_writing.ai.dto.review.openai.toDomain
import com.ord.features.game.variants.sentences_writing.dto.api_requests.FinishSentencesWritingGameAnswers
import com.ord.features.game.variants.sentences_writing.dto.api_responses.FinishedSentencesWritingGameResponse
import com.ord.features.game.variants.sentences_writing.SentencesWritingReviewPostProcessor
import com.ord.features.game.variants.sentences_writing.SentencesWritingScoring
import com.ord.features.game.variants.sentences_writing.dto.api_responses.ReviewedSentencesWritingSingleTopic
import com.ord.features.game.variants.shared.ai.AIGameServiceBase
import com.ord.shared.prompts.AvailablePrompts
import com.ord.shared.prompts.Prompt
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.util.*

@Service
class SentencesWritingAIReviewService(
    private val languageProficiencyService: LanguageProficiencyService,
) : AIGameServiceBase() {
    fun review(
        userId: UUID,
        ongoingGame: OngoingSentencesWritingGameDTO,
        userAnswers: FinishSentencesWritingGameAnswers
    ): Mono<FinishedSentencesWritingGameResponse> {
        return languageProficiencyService
            .findUserProficiencyInLanguageOrThrow(userId, ongoingGame.language)
            .flatMap { languageProficiency ->
                val prompt = Prompt(
                    variant = AvailablePrompts.GAMES_REVIEW_SENTENCES_WRITING,
                    params = mapOf(
                        "language" to ongoingGame.language.toString(),
                        "difficulty" to ongoingGame.difficulty.toString(),
                        "proficiency" to languageProficiency.level.toString(),
                        "serializedAnswers" to serializeUserAnswers(
                            userAnswers = userAnswers,
                            instruction = ongoingGame.properAnswers
                        ),
                    )
                )

                makeGameAIRequest(
                    userId = userId,
                    operationType = AiProviderUsageOperationType.Game.Review.SENTENCES_WRITING,
                    aiResponseTypeReference = object : TypeReference<OpenAISentencesWritingReview>() {},
                    prompt = prompt.toString(),
                    structuredOutput = prompt.variant.structuredOutput,
                    validateResponseBody = { parsedResponse ->
                        val expectedTopicsIds = ongoingGame.properAnswers.map { it.id }

                        parsedResponse is OpenAISentencesWritingReview &&
                                parsedResponse.reviews.size == ongoingGame.properAnswers.size &&
                                parsedResponse.reviews.all { it.topicId in expectedTopicsIds }
                    }
                )
                    .map { it.toDomain() }
            }
            .map { aiReviewedGame ->
                val normalizedReviews = aiReviewedGame.map { reviewedTopic ->
                    val topic = ongoingGame.properAnswers.first { it.id == reviewedTopic.topicId }
                    val userAnswer = userAnswers[reviewedTopic.topicId].orEmpty()

                    SentencesWritingReviewPostProcessor.normalize(
                        review = reviewedTopic,
                        requiredWord = topic.word,
                        userAnswer = userAnswer,
                    )
                }

                val computedScoring = SentencesWritingScoring.computeForGame(normalizedReviews)

                val reviewedAnswers: Set<ReviewedSentencesWritingSingleTopic> = normalizedReviews.map { reviewedTopic ->
                    val topic = ongoingGame.properAnswers.first { it.id == reviewedTopic.topicId }
                    val topicScore = computedScoring.perTopic.getValue(reviewedTopic.topicId)

                    ReviewedSentencesWritingSingleTopic(
                        id = reviewedTopic.topicId,
                        topic = topic.topic,
                        word = topic.word,
                        evaluationCriteria = reviewedTopic.evaluationCriteria,
                        score = topicScore.score,
                        maxScore = computedScoring.perTopicMaxScore.getValue(reviewedTopic.topicId),
                        suggestedCorrectAnswer = reviewedTopic.suggestedCorrectAnswer,
                        scoreBreakdown = topicScore.breakdown,
                    )
                }.toSet()

                FinishedSentencesWritingGameResponse(
                    score = computedScoring.totalScore,
                    maxScore = GamesConfig.GameScoring.MaxScore.SENTENCES_WRITING,
                    reviewedAnswers = reviewedAnswers
                )
            }
    }

    private fun serializeUserAnswers(
        userAnswers: Map<UUID, String>,
        instruction: SentencesWritingProperAnswers
    ): String {
        return instruction.joinToString("\n") { topic ->
            val correspondingUserAnswer: String = userAnswers[topic.id] ?: "❌ no answer provided"

            """
            Topic ID: ${topic.id}.
            - theme: ${topic.topic}
            - word: ${topic.word}
            - user's answer: $correspondingUserAnswer
            """
        }
    }

}