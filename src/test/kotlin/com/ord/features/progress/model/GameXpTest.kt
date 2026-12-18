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
        gameXp(GameGrade.C, GameDifficulty.EASY) shouldBe 50
        gameXp(GameGrade.S, GameDifficulty.EASY) shouldBe 100
        gameXp(GameGrade.A, GameDifficulty.HARD) shouldBe 113
        gameXp(GameGrade.S, GameDifficulty.HARD) shouldBe 150
    }

    @Test
    fun `a failed game still pays a little`() {
        gameXp(GameGrade.D, GameDifficulty.MEDIUM) shouldBe 31
    }

    @Test
    fun `an ungraded game pays nothing`() {
        gameXp(GameGrade.NA, GameDifficulty.HARD) shouldBe 0
    }
}
