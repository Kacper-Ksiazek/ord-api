package com.ord.features.conversation.models.ai_message_tips

import com.ord.features.conversation.api.facades.helpers.ai_responses.OpenAIAIMessageLearningTips
import com.ord.features.conversation.models.ai_message_tips.enums.TipRegister
import com.ord.features.conversation.models.ai_message_tips.jsonb.AnnotatedGrammarTip
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("LearningTipNativeLanguageEquivalentSanitizer")
class LearningTipNativeLanguageEquivalentSanitizerTest {

    private val sanitizer = LearningTipNativeLanguageEquivalentSanitizer

    @Test
    fun `clears native equivalent when it mirrors example sentence translations`() {
        val phrase = "Did you do anything fun or have a chance to relax?"
        val examples = listOf(
            "Did you call your friends or **have a chance to** catch up with them?",
            "Did you go out or stay in for the evening?",
        )
        val wrongNative =
            "Czy zadzwoniłeś do znajomych lub miałeś okazję z nimi porozmawiać? / Czy wyszedłeś, czy zostałeś w domu?"

        sanitizer.sanitize(phrase, examples, wrongNative) shouldBe ""
    }

    @Test
    fun `clears fragment gloss for long phrase`() {
        val phrase = "even if the ending didn't win everyone over"
        val examples = listOf(
            "**Even if** the plan fails, we tried.",
            "She stayed, **even if** she was tired.",
        )
        val fragmentNative = "nawet jeśli / choć"

        sanitizer.sanitize(phrase, examples, fragmentNative) shouldBe ""
    }

    @Test
    fun `keeps valid single translation`() {
        val phrase = "Did you do anything fun or have a chance to relax?"
        val examples = listOf(
            "Did you call your friends or **have a chance to** catch up with them?",
        )
        val goodNative = "Czy zrobiłeś coś fajnego albo miałeś okazję odpocząć?"

        sanitizer.sanitize(phrase, examples, goodNative) shouldBe goodNative
    }

    @Test
    fun `keeps short phrase with slash-separated equivalents`() {
        val phrase = "have a chance to"
        val examples = listOf("You might **have a chance to** visit soon.")
        val alternatives = "mieć okazję / mieć szansę"

        sanitizer.sanitize(phrase, examples, alternatives) shouldBe alternatives
    }

    @Test
    fun `toDomain clears invalid grammar tip translation from mocked AI payload`() {
        val tips = OpenAIAIMessageLearningTips(
            grammarTips = listOf(
                AnnotatedGrammarTip(
                    phrase = "Did you do anything fun or have a chance to relax?",
                    explanation = "Polite inquiry",
                    grammarPoint = "Question form",
                    exampleSentences = listOf(
                        "Did you call your friends or **have a chance to** catch up?",
                        "Did you go out or stay in?",
                    ),
                    register = TipRegister.NEUTRAL,
                    nativeLanguageEquivalent =
                        "Czy zadzwoniłeś do znajomych? / Czy wyszedłeś, czy zostałeś w domu?",
                ),
            ),
            vocabularyTips = emptyList(),
            phraseTips = emptyList(),
        ).toDomain()

        tips.grammarTips.single().nativeLanguageEquivalent shouldBe ""
    }
}