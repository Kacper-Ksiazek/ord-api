package com.ord.features.game.variants.conversation_round.ai

import com.ord.config.GamesConfig.ConversationRound
import com.ord.core.ai_provider_usage.models.AiProviderUsageOperationType
import com.ord.core.langugae_proficiency.service.LanguageProficiencyService
import com.ord.exceptions.REST.BadGatewayException
import com.ord.features.conversation.models.conversation.ConversationDTO
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.ai.dto.openai.OpenAIConversationRoundCards
import com.ord.features.game.variants.conversation_round.cards.ConversationRoundMistake
import com.ord.features.game.variants.conversation_round.cards.ConversationRoundPlainSentence
import com.ord.features.game.variants.conversation_round.cards.normalizeAnswer
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import com.ord.features.game.variants.shared.ai.AIGameServiceBase
import com.ord.shared.prompts.AvailablePrompts
import com.ord.shared.prompts.Prompt
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import tools.jackson.core.type.TypeReference
import java.util.UUID

/** Writes the SAY_IT_BETTER and SAME_RULE cards in one request. */
@Service
class ConversationRoundAIGenerateService(
    private val languageProficiencyService: LanguageProficiencyService,
) : AIGameServiceBase() {

    fun generate(
        userId: UUID,
        conversation: ConversationDTO,
        mistakes: List<ConversationRoundMistake>,
        sentences: List<ConversationRoundPlainSentence>
    ): Mono<List<ConversationRoundStoredCard>> {
        if (mistakes.isEmpty() && sentences.isEmpty()) return Mono.just(emptyList())

        return languageProficiencyService
            .findUserProficiencyInLanguageOrThrow(userId = userId, languageName = conversation.language)
            .flatMap { proficiency ->
                val prompt = Prompt(
                    variant = AvailablePrompts.GAMES_GENERATE_CONVERSATION_ROUND,
                    params = mapOf(
                        "language" to conversation.language.toString(),
                        "level" to conversation.proficiencyLevel.toString(),
                        "generativeContentLanguage" to proficiency.generativeContentLanguage.toString(),
                        "sentences" to sentences.map { it.sentence.toPromptData() }.toNumberedPromptData(),
                        "mistakes" to mistakes.map { it.toPromptLine() }.toNumberedPromptData()
                    )
                )

                makeGameAIRequest(
                    userId = userId,
                    operationType = AiProviderUsageOperationType.Game.Generate.CONVERSATION_ROUND,
                    aiResponseTypeReference = object : TypeReference<OpenAIConversationRoundCards>() {},
                    prompt = prompt.toString(),
                    structuredOutput = prompt.variant.structuredOutput,
                    validateResponseBody = { it != null && isUsable(it, mistakes, sentences) }
                )
            }
            .timeout(
                ConversationRound.AI_CARDS_TIMEOUT,
                Mono.error(BadGatewayException("AI service did not prepare the cards in time. Please try again."))
            )
            .map { toCards(it, mistakes, sentences) }
    }

    private fun ConversationRoundMistake.toPromptLine() =
        "sentence: ${sentence.toPromptData()}, mistake: ${phrase.toPromptData()}, " +
                "correct form: ${correctForm.toPromptData()}, explanation: ${explanation.toPromptData()}"

    private fun isUsable(
        response: OpenAIConversationRoundCards,
        mistakes: List<ConversationRoundMistake>,
        sentences: List<ConversationRoundPlainSentence>
    ): Boolean {
        val (sayItBetter, sameRule) = response
        val sameRuleTexts = listOf(sameRule.rule, sameRule.situation, sameRule.exampleAnswer)

        return sayItBetter.sentenceNumber in 0..sentences.size &&
                sameRule.mistakeNumber in 0..mistakes.size &&
                (sayItBetter.sentenceNumber == 0 || sayItBetter.betterVersion.isNotBlank()) &&
                (sameRule.mistakeNumber == 0 || sameRuleTexts.none { it.isBlank() })
    }

    private fun toCards(
        response: OpenAIConversationRoundCards,
        mistakes: List<ConversationRoundMistake>,
        sentences: List<ConversationRoundPlainSentence>
    ): List<ConversationRoundStoredCard> {
        val (sayItBetter, sameRule) = response

        val sayItBetterCard = sentences.getOrNull(sayItBetter.sentenceNumber - 1)?.let { source ->
            ConversationRoundStoredCard(
                key = source.key,
                type = ConversationRoundCardType.SAY_IT_BETTER,
                sentence = source.sentence,
                answer = sayItBetter.betterVersion.trim()
            )
        }
        val sameRuleCard = mistakes.getOrNull(sameRule.mistakeNumber - 1)?.let { source ->
            ConversationRoundStoredCard(
                key = source.sameRuleKey,
                type = ConversationRoundCardType.SAME_RULE,
                sentence = sameRule.situation.trim(),
                hint = sameRule.rule.trim(),
                answer = sameRule.exampleAnswer.trim()
            )
        }

        return listOfNotNull(sayItBetterCard, sameRuleCard).filterNot { it.showsItsOwnAnswer() }
    }

    private fun ConversationRoundStoredCard.showsItsOwnAnswer(): Boolean =
        listOfNotNull(sentence, hint).any { normalizeAnswer(it).contains(normalizeAnswer(answer)) }
}
