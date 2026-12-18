package com.ord.features.progress.model

import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameGrade
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("gameXp")
class GameXpTest {
    @Test
    fun `base XP is multiplied by grade and difficulty`() {
        gameXp(GameGrade.C, GameDifficulty.EASY, score = 100) shouldBe 50
        gameXp(GameGrade.S, GameDifficulty.EASY, score = 100) shouldBe 100
        gameXp(GameGrade.A, GameDifficulty.HARD, score = 100) shouldBe 113
        gameXp(GameGrade.S, GameDifficulty.HARD, score = 100) shouldBe 150
    }

    @Test
    fun `a failed game still pays a little`() {
        gameXp(GameGrade.D, GameDifficulty.MEDIUM, score = 100) shouldBe 31
    }

    @Test
    fun `an ungraded game pays nothing`() {
        gameXp(GameGrade.NA, GameDifficulty.HARD, score = 100) shouldBe 0
    }

    @Test
    fun `a game without any points pays nothing`() {
        gameXp(GameGrade.D, GameDifficulty.HARD, score = 0) shouldBe 0
    }
}
