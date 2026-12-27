package com.ord.features.game.variants.conversation_round.cards

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.langugae_proficiency.model.enums.LanguageProficiencyLevel
import com.ord.core.word.models.word.enums.WordType
import com.ord.features.conversation.models.ai_message_tips.enums.TipRegister
import com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedVocabularyTip
import com.ord.features.conversation.models.conversation.ConversationDTO
import com.ord.features.conversation.models.conversation.enums.ConversationTone
import com.ord.features.conversation.models.conversation.enums.ConversationType
import com.ord.features.conversation.models.conversation_ai_message_learning_tips.ConversationAIMessageLearningTipsDTO
import com.ord.features.conversation.models.conversation_message.ConversationAIMessageDTO
import com.ord.features.conversation.models.conversation_message.ConversationUserMessageDTO
import com.ord.features.conversation.models.conversation_user_message_analysis.ConversationUserMessageAnalysisDTO
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageErrorType
import com.ord.features.conversation.models.conversation_user_message_analysis.enums.ConversationMessageMistakeSeverity
import com.ord.features.conversation.models.conversation_user_message_analysis.jsonb.ConversationMessageMistake
import com.ord.features.game.model.ongoing_game.json.ConversationRoundStoredCard
import com.ord.features.game.variants.conversation_round.dto.enums.ConversationRoundCardType
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertTimeoutPreemptively
import java.time.Duration
import java.util.UUID

@DisplayName("- Conversation round: choosing cards")
class ConversationRoundPlanTest {
    private val userMessageId = UUID.fromString("00000000-0000-0000-0000-000000000001")
    private val aiMessageId = UUID.fromString("00000000-0000-0000-0000-000000000002")

    private fun mistake(phrase: String, correctForm: String) = ConversationMessageMistake(
        phrase = phrase,
        correctForm = correctForm,
        severity = ConversationMessageMistakeSeverity.MODERATE,
        errorType = ConversationMessageErrorType.GRAMMAR,
        explanation = "Because."
    )

    private fun tip(word: String, definition: String, vararg examples: String) = AnnotatedVocabularyTip(
        word = word,
        definition = definition,
        usageNote = "",
        wordType = WordType.PHRASE,
        exampleSentences = examples.toList(),
        register = TipRegister.NEUTRAL,
        nativeLanguageEquivalent = ""
    )

    private fun material(
        userMessage: String = "Hello.",
        mistakes: List<ConversationMessageMistake> = emptyList(),
        aiMessage: String = "Hello!",
        tips: List<AnnotatedVocabularyTip> = emptyList(),
        isSabotage: Boolean = false
    ) = ConversationRoundMaterial(
        ConversationDTO(
            id = UUID.randomUUID(),
            topic = "Weekend",
            language = LanguageName.ENGLISH,
            proficiencyLevel = LanguageProficiencyLevel.B1,
            type = ConversationType.SMALL_TALK,
            aiTone = ConversationTone.FRIENDLY,
            aiInterlocutorName = "Alex",
            aiInterlocutorAvatarId = "AVATAR_ALPHA",
            messages = mutableListOf(
                ConversationUserMessageDTO(
                    id = userMessageId,
                    messageOrder = 1,
                    content = userMessage,
                    analysis = ConversationUserMessageAnalysisDTO(
                        id = UUID.randomUUID(),
                        isSabotage = isSabotage,
                        tutorComment = "",
                        grammar = 5,
                        vocabulary = 5,
                        naturalness = 5,
                        coherenceWithContext = 5,
                        mistakes = LinkedHashSet(mistakes),
                        strengths = emptySet(),
                        suggestions = emptySet(),
                        messageId = userMessageId,
                        correctedMessage = null
                    )
                ),
                ConversationAIMessageDTO(
                    id = aiMessageId,
                    messageOrder = 2,
                    content = aiMessage,
                    learningTips = ConversationAIMessageLearningTipsDTO(
                        id = UUID.randomUUID(),
                        grammarTips = emptySet(),
                        vocabularyTips = LinkedHashSet(tips),
                        phraseTips = emptySet(),
                        messageId = aiMessageId
                    )
                )
            )
        )
    )

    private fun plan(material: ConversationRoundMaterial, missed: Set<String> = emptySet()) =
        ConversationRoundPlan(material, completedCardKeys = emptySet(), missedCardKeys = missed)

    private fun ConversationRoundStoredCard.withoutId() = copy(id = userMessageId)

    @Test
    fun `the order of the stored sets does not matter`() {
        val mistakes = listOf(mistake("She have", "She has"), mistake("He go", "He goes"), mistake("They was", "They were"))
        val tips = listOf(
            tip("unwind", "to relax", "I unwind at home."),
            tip("cozy", "warm and pleasant", "The room is cozy."),
            tip("cozy", "nice and warm", "What a cozy place.")
        )
        val message = "She have a cat. He go home. They was tired."

        val first = plan(material(message, mistakes, tips = tips)).complete(emptyList())
        val second = plan(material(message, mistakes.reversed(), tips = tips.reversed())).complete(emptyList())

        first.map { it.withoutId() } shouldContainExactly second.map { it.withoutId() }
    }

    @Test
    fun `mistakes that cannot be shown clearly are skipped`() {
        material(
            userMessage = "I go home. Then I go out. It was a hour ago. She have went there. He like it.",
            mistakes = listOf(
                mistake("I go", "I went"), // twice in the message
                mistake("a", "an"), // the client would highlight the "a" in "was"
                mistake("have went", "went"),
                mistake("went", "gone"), // contradicts the previous one
                mistake("not in the text", "x"),
                mistake("He like", "He like"), // not a correction
                mistake("He like it", "He likes it")
            )
        ).mistakes.map { it.phrase } shouldContainExactly listOf("have went", "He like it")
    }

    @Test
    fun `a sentence with several mistakes gives way to other sentences and lists the other mistakes for the review`() {
        val material = material(
            userMessage = "She have a cat and it like me. They was tired.",
            mistakes = listOf(mistake("She have", "She has"), mistake("it like", "it likes"), mistake("They was", "They were"))
        )

        val cards = plan(material).complete(emptyList())

        cards.map { it.phrase } shouldContainExactly listOf("She have", "They was", "it like")
        cards.first().sentence shouldBe "She have a cat and it like me."
        cards.first().otherMistakes shouldContainExactly listOf("it like -> it likes")
    }

    @Test
    fun `a gap card does not show its answer in another form`() {
        val cards = material(
            aiMessage = "Do not neglect your health.",
            tips = listOf(
                tip("neglect", "neglecting something means giving it too little care", "He neglected it and will neglect it again."),
                tip("missing phrase", "is in no sentence", "Something else.")
            )
        ).gapCards

        cards shouldHaveSize 1
        cards.single().sentence shouldBe "Do not ___ your health."
        cards.single().hint shouldBe "___ something means giving it too little care"
    }

    @Test
    fun `common words of a phrase stay readable in the hint`() {
        val meaning = "A casual way to ask someone about their recent activities or experiences, " +
                "showing friendly interest in what they've been doing."

        val card = material(
            tips = listOf(tip("What have you been up to?", meaning, "So, **what have you been up to?**"))
        ).gapCards.single()

        card.sentence shouldBe "So, ___"
        card.hint shouldBe meaning
        card.reviewWithoutAI("what have you been up to")?.score shouldBe WordAnswerScore.CORRECT
    }

    @Test
    fun `a phrase that is a complete sentence on its own is skipped`() {
        material(
            aiMessage = "Hey! Long time no see. What have you been up to?",
            tips = listOf(tip("What have you been up to?", "A casual question", "Hey! Long time no see. What have you been up to?"))
        ).gapCards.shouldBeEmpty()
    }

    @Test
    fun `a hint hides the whole phrase and its distinctive words with at most one gap`() {
        maskAnswer("What have you been up to is a casual question.", "What have you been up to?") shouldBe
                "___ is a casual question."
        maskAnswer("Breaking the tension when people meet", "break the ice") shouldBe "___ the tension when people meet"
        maskAnswer("to be gravitating towards something", "gravitate towards") shouldBe "to be ___ something"
        maskAnswer("a relaxing thing helps you relax", "relax") shouldBe null

        material(tips = listOf(tip("relax", "a relaxing thing helps you relax", "I relax at home."))).gapCards
            .shouldBeEmpty()
    }

    @Test
    fun `a meaning that would end with the gap gives no hint`() {
        maskAnswer("Having attractive natural views or scenery.", "scenic") shouldBe null
        maskAnswer("a quick trip (a getaway)", "getaway") shouldBe null
        maskAnswer("Having scenery that is attractive", "scenic") shouldBe "Having ___ that is attractive"
    }

    @Test
    fun `a meaning that shows a short phrase in another form gives no hint`() {
        mapOf(
            "give up" to "Giving up means to stop trying",
            "look up" to "when you look something up in a dictionary",
            "hang out" to "People who hung out together spent time together",
            "run out" to "Running out of something means having none left"
        ).forEach { (phrase, meaning) -> maskAnswer(meaning, phrase) shouldBe null }

        maskAnswer("to stop trying", "give up") shouldBe "to stop trying"
        maskAnswer("to give up is to stop trying", "give up") shouldBe "to ___ is to stop trying"
        maskAnswer("to go quickly before the shop is out of bread", "run out") shouldBe
                "to go quickly before the shop is out of bread"
    }

    @Test
    fun `a sentence that shows a short phrase in another form is skipped`() {
        val meaning = "to stop trying"

        material(tips = listOf(tip("give up", meaning, "He gave up, don't give up."))).gapCards.shouldBeEmpty()
        material(tips = listOf(tip("give up", meaning, "He gave up, don't give up.", "He never wants to give up.")))
            .gapCards.single().sentence shouldBe "He never wants to ___."
    }

    @Test
    fun `spaces around a stored mistake do not matter`() {
        val material = material(
            userMessage = "Yesterday I go home. We was very happy there.",
            mistakes = listOf(mistake(" I go", "I went "), mistake("We was ", " We were"))
        )

        material.mistakes.map { it.phrase to it.correctForm } shouldContainExactly
                listOf("I go" to "I went", "We was" to "We were")
        material.plainSentences.shouldBeEmpty()

        val card = plan(material).complete(emptyList()).first { it.phrase == "I go" }
        card.reviewWithoutAI("Yesterday I go home.") shouldBe null
        card.reviewWithoutAI("Yesterday I went home.")?.score shouldBe WordAnswerScore.CORRECT
    }

    @Test
    fun `retyping the wrong sentence is not a fix when the phrase is not in it`() {
        val card = ConversationRoundStoredCard(
            key = "key",
            type = ConversationRoundCardType.FIX_MISTAKE,
            sentence = "She have a cat.",
            phrase = " She have",
            answer = "She has"
        )

        card.reviewWithoutAI("She have a cat.") shouldBe null
    }

    @Test
    fun `sentences end at punctuation and line breaks, also after very long whitespace`() {
        fun sentences(text: String) = sentenceRanges(text).map { text.substring(it) }

        sentences("One.  Two!\nThree \n\n four  five? Six") shouldContainExactly
                listOf("One.", "Two!", "Three", "four  five?", "Six")
        assertTimeoutPreemptively(Duration.ofSeconds(2)) {
            sentences("One${" ".repeat(60_000)}two. Three") shouldHaveSize 2
        }
    }

    @Test
    fun `cards that give each other away are not in one round`() {
        val material = material(
            tips = listOf(
                tip("birds of prey", "animals that hunt", "Eagles are birds of prey."),
                tip("gravitate towards", "to be attracted to", "Tourists gravitate towards the birds of prey.")
            )
        )

        material.gapCards shouldHaveSize 2
        plan(material).complete(emptyList()) shouldHaveSize 1
    }

    @Test
    fun `the AI does not get a mistake or a sentence that belongs to a chosen card`() {
        val material = material(
            userMessage = "She have a cat. They was tired. He like it. We unwind there every day. I love my old garden.",
            mistakes = listOf(mistake("She have", "She has"), mistake("They was", "They were"), mistake("He like", "He likes")),
            tips = listOf(tip("unwind", "to relax", "I like to unwind."))
        )

        with(plan(material)) {
            sameRuleMistakes.map { it.phrase } shouldContainExactly listOf("He like")
            plainSentences.map { it.sentence } shouldContainExactly listOf("I love my old garden.")
        }
    }

    @Test
    fun `sabotage gives no cards`() {
        with(material("I love my old garden.", listOf(mistake("old", "older")), isSabotage = true)) {
            mistakes.shouldBeEmpty()
            plainSentences.shouldBeEmpty()
        }
    }

    @Test
    fun `letter case counts when it is the mistake`() {
        val card = ConversationRoundStoredCard(
            key = "key",
            type = ConversationRoundCardType.FIX_MISTAKE,
            sentence = "I speak english.",
            phrase = "english",
            answer = "English"
        )

        card.reviewWithoutAI("english") shouldBe null
        card.reviewWithoutAI("English")?.score shouldBe WordAnswerScore.CORRECT
        card.reviewWithoutAI("I speak English.")?.score shouldBe WordAnswerScore.CORRECT
    }
}
