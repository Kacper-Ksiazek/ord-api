package com.ord.controllers.ai_explainer.ai_explainer

import com.ord.config.properties.SessionProperties
import com.ord.core.ai_provider_usage.repositories.AiProviderUsageRepository
import com.ord.core.auth.repositories.OtpCodeRepository
import com.ord.core.langugae_proficiency.LanguageProficiencyRepository
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.security.UserRepository
import com.ord.features.ai_explainer.api.requests.ExplainPhraseFollowUpRequest
import com.ord.features.ai_explainer.api.requests.ExplainPhraseRequest
import com.ord.features.ai_explainer.api.requests.ExplainPhraseSuggestActionsRequest
import com.ord.features.ai_explainer.model.enums.ExplainPhraseFollowUpAction
import com.ord.features.ai_explainer.model.enums.ExplainPhraseKind
import com.ord.features.ai_explainer.models.explanation.AIExplanationEntity
import com.ord.features.ai_explainer.models.explanation.AIExplanationMapper
import com.ord.features.ai_explainer.repositories.AIExplanationRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotBeBlank
import java.util.UUID
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "180000")
@DisplayName("- AIExplainerController - Saved explanations - create on stream end, update on follow-up, delete on demand")
class TestAIExplainerFacadeSavedExplanations @Autowired constructor(
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    webClient: WebTestClient,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository,
    aiExplanationRepository: AIExplanationRepository,
    aiExplanationMapper: AIExplanationMapper
) : AIExplainerTestBase(
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    webClient = webClient,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository,
    aiExplanationRepository = aiExplanationRepository,
    aiExplanationMapper = aiExplanationMapper
) {

    private fun findSavedNow(id: UUID) =
        aiExplanationRepository.findByIdAndUserId(id, authenticatedUser.userInfo.id).block()

    /**
     * The stubbed AI client ends the stream without waiting for the fire-and-forget write that follows it
     * (the real stream does wait), so tests poll until the expected state shows up. Under parallel test load
     * the write can take a few seconds, hence the generous limit.
     */
    private fun awaitSaved(
        id: UUID,
        condition: (AIExplanationEntity?) -> Boolean = { it != null }
    ): AIExplanationEntity? {
        var saved = findSavedNow(id)
        var attempts = 0

        while (!condition(saved) && attempts < 100) {
            Thread.sleep(100)
            saved = findSavedNow(id)
            attempts++
        }

        return saved
    }

    private fun findSaved(id: UUID) = awaitSaved(id)

    /**
     * Explains "hund" under [id] and waits until the explanation row exists: follow-ups and suggest-actions
     * only UPDATE that row, so sending them before the INSERT lands would silently update nothing.
     */
    private fun explainAndAwaitSaved(id: UUID): String {
        val explanation = aiExplainerAPIClient.explainPhrase(
            body = ExplainPhraseRequest(phrase = "hund", language = LanguageName.NORWEGIAN, explanationId = id),
            user = authenticatedUser
        ).explanation
        awaitSaved(id) shouldNotBe null
        return explanation
    }

    @Test
    fun `should save the explanation when the explain stream finishes`() {
        val id = UUID.randomUUID()

        val response = aiExplainerAPIClient.explainPhrase(
            body = ExplainPhraseRequest(phrase = "hund", language = LanguageName.NORWEGIAN, explanationId = id),
            user = authenticatedUser
        )

        response.status shouldBe HttpStatus.OK
        val saved = findSaved(id)
        saved shouldNotBe null
        saved!!.phrase shouldBe "hund"
        saved.language shouldBe LanguageName.NORWEGIAN
        saved.explanation.shouldNotBeBlank()
    }

    @Test
    fun `should not save anything when explanationId is omitted`() {
        aiExplainerAPIClient.explainPhrase(
            body = ExplainPhraseRequest(phrase = "hund", language = LanguageName.NORWEGIAN),
            user = authenticatedUser
        )

        aiExplanationRepository.findAllByUserId(authenticatedUser.userInfo.id).collectList().block()!!.size shouldBe 0
    }

    @Test
    fun `should store a follow-up on the existing entry`() {
        val id = UUID.randomUUID()
        val explanation = explainAndAwaitSaved(id)

        aiExplainerAPIClient.followUpExplainPhrase(
            body = ExplainPhraseFollowUpRequest(
                phrase = "hund",
                language = LanguageName.NORWEGIAN,
                previousExplanation = explanation,
                action = ExplainPhraseFollowUpAction.SIMPLER,
                explanationId = id
            ),
            user = authenticatedUser
        ).status shouldBe HttpStatus.OK

        val saved = awaitSaved(id) { entity ->
            entity != null && aiExplanationMapper.deserializeFollowUps(entity.followUps).isNotEmpty()
        }!!
        val followUps = aiExplanationMapper.deserializeFollowUps(saved.followUps)
        followUps.keys shouldBe setOf(ExplainPhraseFollowUpAction.SIMPLER)
        followUps.getValue(ExplainPhraseFollowUpAction.SIMPLER).shouldNotBeBlank()
    }

    @Test
    fun `should store new follow-up actions side by side under their own keys`() {
        val id = UUID.randomUUID()
        val explanation = explainAndAwaitSaved(id)

        listOf(ExplainPhraseFollowUpAction.COMMON_MISTAKES, ExplainPhraseFollowUpAction.USED_WITH).forEach {
            aiExplainerAPIClient.followUpExplainPhrase(
                body = ExplainPhraseFollowUpRequest(
                    phrase = "hund",
                    language = LanguageName.NORWEGIAN,
                    previousExplanation = explanation,
                    action = it,
                    explanationId = id
                ),
                user = authenticatedUser
            ).status shouldBe HttpStatus.OK
        }

        aiExplanationMapper.deserializeFollowUps(
            awaitSaved(id) { entity ->
                entity != null && aiExplanationMapper.deserializeFollowUps(entity.followUps).size == 2
            }!!.followUps
        ).keys shouldBe
            setOf(ExplainPhraseFollowUpAction.COMMON_MISTAKES, ExplainPhraseFollowUpAction.USED_WITH)
    }

    @Test
    fun `200 - suggest-actions should return ranked actions and save the kind`() {
        val id = UUID.randomUUID()
        val explanation = explainAndAwaitSaved(id)

        val response = aiExplainerAPIClient.suggestActions(
            body = ExplainPhraseSuggestActionsRequest(
                phrase = "hund",
                language = LanguageName.NORWEGIAN,
                explanation = explanation,
                explanationId = id
            ),
            user = authenticatedUser
        )

        response.status shouldBe HttpStatus.OK
        response.body!!.kind shouldBe ExplainPhraseKind.WORD_OR_PHRASE
        // The model decides the order, so only assert that the top pick is a valid action for the kind.
        (response.body!!.actions.first() in ExplainPhraseKind.WORD_OR_PHRASE.allowedActions) shouldBe true
        response.body!!.actions.toSet() shouldBe ExplainPhraseKind.WORD_OR_PHRASE.allowedActions.toSet()
        awaitSaved(id) { it?.kind != null }!!.kind shouldBe ExplainPhraseKind.WORD_OR_PHRASE
    }

    @Test
    fun `400 - suggest-actions without proficiency in the language should fail`() {
        aiExplainerAPIClient.suggestActions(
            body = ExplainPhraseSuggestActionsRequest(
                phrase = "hola",
                language = LanguageName.SPANISH,
                explanation = "Hello."
            ),
            user = authenticatedUser
        ).status shouldBe HttpStatus.BAD_REQUEST
    }

    @Test
    fun `401 - suggest-actions without authentication should fail`() {
        aiExplainerAPIClient.suggestActions(
            body = ExplainPhraseSuggestActionsRequest(
                phrase = "hund",
                language = LanguageName.NORWEGIAN,
                explanation = "A dog."
            )
        ).status shouldBe HttpStatus.UNAUTHORIZED
    }

    @Test
    fun `200 - should list the user's saved explanations newest first and only theirs`() {
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        // One after another, each saved before the next, so "newest first" does not depend on async write order.
        listOf(first, second).forEach { explainAndAwaitSaved(it) }

        val listed = aiExplainerAPIClient.getExplanations(authenticatedUser)

        listed.status shouldBe HttpStatus.OK
        listed.body!!.map { it.id } shouldBe listOf(second, first)
        aiExplainerAPIClient.getExplanations(mockAuthenticatedUser()).body!!.size shouldBe 0
    }

    @Test
    fun `200 - should return one saved explanation by id`() {
        val id = UUID.randomUUID()
        aiExplainerAPIClient.explainPhrase(
            body = ExplainPhraseRequest(phrase = "hund", language = LanguageName.NORWEGIAN, explanationId = id),
            user = authenticatedUser
        )
        awaitSaved(id)

        val response = aiExplainerAPIClient.getExplanation(id, authenticatedUser)

        response.status shouldBe HttpStatus.OK
        response.body!!.id shouldBe id
        response.body!!.phrase shouldBe "hund"
        response.body!!.explanation.shouldNotBeBlank()
    }

    @Test
    fun `404 - unknown or foreign explanation should not be returned`() {
        val id = UUID.randomUUID()
        aiExplainerAPIClient.explainPhrase(
            body = ExplainPhraseRequest(phrase = "hund", language = LanguageName.NORWEGIAN, explanationId = id),
            user = authenticatedUser
        )
        awaitSaved(id)

        aiExplainerAPIClient.getExplanation(UUID.randomUUID(), authenticatedUser).status shouldBe HttpStatus.NOT_FOUND
        aiExplainerAPIClient.getExplanation(id, mockAuthenticatedUser()).status shouldBe HttpStatus.NOT_FOUND
    }

    @Test
    fun `401 - getting one explanation without authentication should fail`() {
        aiExplainerAPIClient.getExplanation(UUID.randomUUID()).status shouldBe HttpStatus.UNAUTHORIZED
    }

    @Test
    fun `401 - listing without authentication should fail`() {
        aiExplainerAPIClient.getExplanations().status shouldBe HttpStatus.UNAUTHORIZED
    }

    @Test
    fun `204 - should delete the saved explanation`() {
        val id = UUID.randomUUID()
        aiExplainerAPIClient.explainPhrase(
            body = ExplainPhraseRequest(phrase = "hund", language = LanguageName.NORWEGIAN, explanationId = id),
            user = authenticatedUser
        )

        findSaved(id) shouldNotBe null // the write lands asynchronously; wait for it before deleting
        aiExplainerAPIClient.deleteExplanation(id, authenticatedUser).status shouldBe HttpStatus.NO_CONTENT

        findSavedNow(id) shouldBe null
    }

    @Test
    fun `204 - deleting a missing explanation should be a no-op`() {
        aiExplainerAPIClient.deleteExplanation(UUID.randomUUID(), authenticatedUser).status shouldBe HttpStatus.NO_CONTENT
    }

    @Test
    fun `should not delete another user's explanation`() {
        val id = UUID.randomUUID()
        aiExplainerAPIClient.explainPhrase(
            body = ExplainPhraseRequest(phrase = "hund", language = LanguageName.NORWEGIAN, explanationId = id),
            user = authenticatedUser
        )
        val otherUser = mockAuthenticatedUser()

        aiExplainerAPIClient.deleteExplanation(id, otherUser).status shouldBe HttpStatus.NO_CONTENT

        findSaved(id) shouldNotBe null
    }

    @Test
    fun `401 - delete without authentication should fail`() {
        aiExplainerAPIClient.deleteExplanation(UUID.randomUUID()).status shouldBe HttpStatus.UNAUTHORIZED
    }
}
