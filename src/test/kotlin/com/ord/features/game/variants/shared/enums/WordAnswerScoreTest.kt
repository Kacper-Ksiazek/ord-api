package com.ord.features.game.variants.shared.enums

import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty.EASY
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty.HARD
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty.MEDIUM
import com.ord.features.game.variants.shared.enums.WordAnswerScore.CORRECT
import com.ord.features.game.variants.shared.enums.WordAnswerScore.HALF_CORRECT
import com.ord.features.game.variants.shared.enums.WordAnswerScore.INCORRECT
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@DisplayName("WordAnswerScore.reviewUserAnswer")
class WordAnswerScoreTest {
    private fun review(userAnswer: String?, expectedAnswer: String, difficulty: GameDifficulty) =
        WordAnswerScore.reviewUserAnswer(
            userAnswer = userAnswer,
            expectedAnswer = expectedAnswer,
            difficulty = difficulty,
        )

    @Nested
    @DisplayName("Correct answers")
    inner class Correct {
        @Test
        fun `exact answer is correct on every difficulty`() {
            GameDifficulty.entries.forEach { review("apple", "apple", it) shouldBe CORRECT }
        }

        @Test
        fun `case and surrounding whitespace are ignored`() {
            review("  ApPlE ", "apple", HARD) shouldBe CORRECT
            review("apple", " Apple ", HARD) shouldBe CORRECT
        }

        @Test
        fun `very short words can be correct`() {
            review("go", "go", EASY) shouldBe CORRECT
            review("I", "i", EASY) shouldBe CORRECT
        }
    }

    @Nested
    @DisplayName("Missing or extra letters")
    inner class LengthMismatch {
        @Test
        fun `missing, empty and blank answers are incorrect`() {
            GameDifficulty.entries.forEach { difficulty ->
                listOf(null, "", "   ").forEach { review(it, "apple", difficulty) shouldBe INCORRECT }
                review("", "a", difficulty) shouldBe INCORRECT
            }
        }

        @Test
        fun `truncated answer is incorrect`() {
            GameDifficulty.entries.forEach { review("a", "apple", it) shouldBe INCORRECT }
        }

        @Test
        fun `answer with many extra letters is incorrect`() {
            GameDifficulty.entries.forEach { review("applesauce", "apple", it) shouldBe INCORRECT }
        }

        @Test
        fun `one extra letter is one mistake`() {
            review("apples", "apple", EASY) shouldBe HALF_CORRECT
            review("apples", "apple", MEDIUM) shouldBe HALF_CORRECT
            review("apples", "apple", HARD) shouldBe INCORRECT
        }

        @Test
        fun `one dropped letter is one mistake, wherever it is`() {
            listOf("umbersome", "cumbrsome", "cumbersom").forEach {
                review(it, "cumbersome", MEDIUM) shouldBe HALF_CORRECT
                review(it, "cumbersome", HARD) shouldBe INCORRECT
            }
        }
    }

    @Nested
    @DisplayName("Allowed mistakes per difficulty")
    inner class AllowedMistakes {
        @Test
        fun `one wrong letter is allowed on easy and medium`() {
            review("appke", "apple", EASY) shouldBe HALF_CORRECT
            review("appke", "apple", MEDIUM) shouldBe HALF_CORRECT
            review("appke", "apple", HARD) shouldBe INCORRECT
        }

        @Test
        fun `two mistakes are allowed only on easy`() {
            review("cunbersone", "cumbersome", EASY) shouldBe HALF_CORRECT
            review("cunbersone", "cumbersome", MEDIUM) shouldBe INCORRECT
        }

        @Test
        fun `three mistakes are never allowed`() {
            review("cunbersonr", "cumbersome", EASY) shouldBe INCORRECT
        }
    }

    @Nested
    @DisplayName("Short words")
    inner class ShortWords {
        @Test
        fun `unrelated answer to a short word is incorrect`() {
            review("b", "a", EASY) shouldBe INCORRECT
            review("no", "go", EASY) shouldBe INCORRECT
            review("dot", "cat", EASY) shouldBe INCORRECT
            review("bond", "bird", EASY) shouldBe INCORRECT
        }

        @Test
        fun `one mistake is still allowed from three letters up`() {
            review("cst", "cat", EASY) shouldBe HALF_CORRECT
            review("frm", "firm", MEDIUM) shouldBe HALF_CORRECT
        }
    }

    @Nested
    @DisplayName("Phrases and non-ASCII letters")
    inner class PhrasesAndAlphabets {
        @Test
        fun `phrase is compared as a whole`() {
            review("Out of the blue", "out of the blue", HARD) shouldBe CORRECT
            review("out of teh blue", "out of the blue", EASY) shouldBe HALF_CORRECT
            review("outof the blue", "out of the blue", MEDIUM) shouldBe HALF_CORRECT
            review("out of the", "out of the blue", EASY) shouldBe INCORRECT
        }

        @Test
        fun `non-ASCII letters count as one letter each`() {
            review("ŻÓŁĆ", "żółć", HARD) shouldBe CORRECT
            review("mądrosc", "mądrość", EASY) shouldBe HALF_CORRECT
            review("Madchen", "Mädchen", MEDIUM) shouldBe HALF_CORRECT
            review("Madchen", "Mädchen", HARD) shouldBe INCORRECT
        }
    }
}
