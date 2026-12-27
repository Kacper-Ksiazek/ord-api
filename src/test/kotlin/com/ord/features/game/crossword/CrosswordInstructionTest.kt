package com.ord.features.game.crossword

import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.variants.crossword.ai.dto.AIGeneratedCrossword
import com.ord.features.game.variants.crossword.dto.CrosswordInstruction
import com.ord.features.game.variants.crossword.dto.helpers.question.CrosswordQuestion
import com.ord.shared.utils.hideLetters
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class CrosswordInstructionTest {

    @Test
    fun `Final word written in capitals stays hidden and is linked to letters on the board`() {
        val words = listOf("harbour", "rope", "party")

        val instruction = CrosswordInstruction.construct(
            aiGeneratedQuestions = AIGeneratedCrossword(
                answer = "A RAY OF HOPE",
                answerExplanation = "A small sign that things may improve.",
                questions = words.map { CrosswordQuestion(word = it, clue = "clue") }
            )
        )

        // No word contains "f", so it is the only letter without a link
        val linkedIndexes = instruction.questions.flatMap { it.lettersInAnswer.orEmpty() }.map { it.indexInPassword }
        assertThat(linkedIndexes).containsExactlyInAnyOrder(0, 2, 3, 4, 6, 9, 10, 11, 12)

        // At most three letters are revealed on purpose, the linked ones must not be added to them
        val shownLetters = instruction.hideLetters(GameDifficulty.HARD).answer.count { it.isLetter() }
        assertThat(shownLetters).isBetween(1, 3)
    }

    @Test
    fun `Punctuation is not a letter to guess`() {
        assertThat("what's up?".hideLetters()).isEqualTo("****'* **?")
    }
}
