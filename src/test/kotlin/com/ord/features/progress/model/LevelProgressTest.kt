package com.ord.features.progress.model

import com.ord.config.ProgressConfig
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("LevelProgress")
class LevelProgressTest {
    @Test
    fun `a new user is on level 1 with no XP collected`() {
        LevelProgress.fromTotalXp(0) shouldBe LevelProgress(level = 1, xpIntoLevel = 0, xpForNextLevel = 100)
    }

    @Test
    fun `level goes up exactly at the threshold`() {
        LevelProgress.fromTotalXp(99).level shouldBe 1
        LevelProgress.fromTotalXp(100) shouldBe LevelProgress(level = 2, xpIntoLevel = 0, xpForNextLevel = 182)
    }

    @Test
    fun `xp into level is measured from the start of the current level`() {
        val progress = LevelProgress.fromTotalXp(150)

        progress.level shouldBe 2
        progress.xpIntoLevel shouldBe 50
    }

    @Test
    fun `every next level is longer than the previous one`() {
        val spans = (1..30).map {
            LevelProgress.fromTotalXp(ProgressConfig.Levels.xpRequiredFor(it)).xpForNextLevel
        }

        spans.zipWithNext().forEach { (previous, next) -> next shouldBeGreaterThan previous }
    }
}
