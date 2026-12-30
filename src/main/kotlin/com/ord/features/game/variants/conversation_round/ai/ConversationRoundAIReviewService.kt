package com.ord.features.game.variants.conversation_round.ai

import com.ord.config.GamesConfig.ConversationRound
import com.ord.core.ai_provider_usage.models.AiProviderUsageOperationType
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.langugae_proficiency.service.LanguageProficiencyService
import com.ord.exceptions.REST.BadGatewayException
import com.ord.features.game.model.ongoing_game.json.ConversationRoundCardResult
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.ai.dto.openai.OpenAIConversationRoundReview
import com.ord.features.game.variants.shared.ai.AIGameServiceBase
import com.ord.shared.prompts.AvailablePrompts
import com.ord.shared.prompts.Prompt
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import tools.jackson.core.type.TypeReference
import java.util.UUID

@Service
class ConversationRoundAIReviewService(
    private val languageProficiencyService: LanguageProficiencyService,
) : AIGameServiceBase() {

    fun review(
        userId: UUID,
        language: LanguageName,
        card: ConversationRoundStoredCard,
        answer: String
    ): Mono<ConversationRoundCardResult> {
        return languageProficiencyService
            .findUserProficiencyInLanguageOrThrow(userId = userId, languageName = language)
            .flatMap { proficiency ->
                val prompt = Prompt(
                    variant = AvailablePrompts.GAMES_REVIEW_CONVERSATION_ROUND,
                    params = mapOf(
                        "language" to language.toString(),
                        "level" to proficiency.level.toString(),
                        "generativeContentLanguage" to proficiency.generativeContentLanguage.toString(),
                        "taskType" to card.type.toString(),
                        "sentence" to card.sentence.toPromptData(),
                        "phrase" to (card.phrase?.toPromptData() ?: "NONE"),
                        "otherMistakes" to card.otherMistakes.map { it.toPromptData() }.toNumberedPromptData(),
                        "rule" to (card.hint?.toPromptData() ?: "NONE"),
                        "correctAnswer" to card.answer.toPromptData(),
                        "answer" to answer.toPromptData()
                    )
                )

                makeGameAIRequest(
                    userId = userId,
                    operationType = AiProviderUsageOperationType.Game.Review.CONVERSATION_ROUND,
                    aiResponseTypeReference = object : TypeReference<OpenAIConversationRoundReview>() {},
                    prompt = prompt.toString(),
                    structuredOutput = prompt.variant.structuredOutput,
                    validateResponseBody = { it != null && it.feedback.isNotBlank() }
                )
            }
            .timeout(
                ConversationRound.AI_REVIEW_TIMEOUT,
                Mono.error(BadGatewayException("AI service did not review the answer in time. Please try again."))
            )
            .map { ConversationRoundCardResult(score = it.score, feedback = it.feedback.trim()) }
    }
}
