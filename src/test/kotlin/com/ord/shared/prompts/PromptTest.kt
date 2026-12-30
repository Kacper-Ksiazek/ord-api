package com.ord.shared.prompts

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Prompt")
class PromptTest {
    private val variant = AvailablePrompts.GAMES_GENERATE_WORDS_TYPING
    private val params = mapOf(
        "difficulty" to "EASY",
        "language" to "ENGLISH",
        "proficiency" to "B2",
        "amountOfQuestions" to "8",
        "generativeContentLanguage" to "POLISH",
        "words" to "- apple",
    )

    @Test
    fun `replaces every placeholder`() {
        val prompt = Prompt(variant, params).toString()

        prompt shouldContain "- apple"
        prompt shouldNotContain "{{"
    }

    @Test
    fun `keeps braces typed by the user as plain text`() {
        val userText = "I write {{ name }} and {{language}} and {{ in templates, it costs \$5"

        Prompt(variant, params + ("words" to userText)).toString() shouldContain userText
    }

    @Test
    fun `fails when a param is missing`() {
        val error = shouldThrow<Exception> { Prompt(variant, params - "words" - "language") }

        error.message shouldContain "language"
        error.message shouldContain "words"
    }
}
