package com.ord.stubs.ai

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("AIPromptParsingUtils")
class AIPromptParsingUtilsTest {
    @Test
    fun `parseFillGapsItems should extract sourceWord from formatted prompt lines`() {
        val prompt = """
            ### INPUT WORDS (process in this exact order):

            1. sourceWord: "verbose" | translation: — | definition: — | type: — | extraMark: —
            2. sourceWord: "dude" | translation: "stary" | definition: — | type: "NOUN" | extraMark: "SLANG"

            ### TASK:
        """.trimIndent()

        AIPromptParsingUtils.parseFillGapsItems(prompt) shouldBe listOf(
            ParsedFillGapsPromptItem(sourceWord = "verbose"),
            ParsedFillGapsPromptItem(
                sourceWord = "dude",
                translation = "stary",
                type = "NOUN",
                extraMark = "SLANG",
            ),
        )
    }

    @Test
    fun `parseFillGapsInputWords should return only source words`() {
        val prompt = """
            ### INPUT WORDS (process in this exact order):

            1. sourceWord: "hello" | translation: — | definition: — | type: — | extraMark: —

            ### TASK:
        """.trimIndent()

        AIPromptParsingUtils.parseFillGapsInputWords(prompt) shouldBe listOf("hello")
    }

    @Test
    fun `parseSentencesWritingAnswerBlocks reads topic word and user answer`() {
        val topicId = "29a35f39-e403-4103-874b-202aa8211e14"
        val prompt = """
            Topic ID: $topicId.
            - theme: Write about something you bought.
            - word: paid-for
            - user's answer: The banana paid-for yesterday are flying purple yesterday.
        """.trimIndent()

        AIPromptParsingUtils.parseSentencesWritingAnswerBlocks(prompt) shouldBe listOf(
            AIPromptParsingUtils.SentencesWritingAnswerBlock(
                topicId = java.util.UUID.fromString(topicId),
                word = "paid-for",
                userAnswer = "The banana paid-for yesterday are flying purple yesterday.",
            ),
        )
    }

    @Test
    fun `parseSelectedAvatarGender and id should read fixed avatar section from interlocutor prompt`() {
        val prompt = """
            ### SELECTED AVATAR (fixed — do not change):

            - **Avatar ID**: AVATAR_DELTA
            - **Gender**: MALE
            - **Appearance**: Man with neatly combed blonde hair
        """.trimIndent()

        AIPromptParsingUtils.parseSelectedAvatarId(prompt) shouldBe "AVATAR_DELTA"
        AIPromptParsingUtils.parseSelectedAvatarGender(prompt) shouldBe "MALE"
    }
}
