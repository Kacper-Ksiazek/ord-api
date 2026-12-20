package com.ord.features.progress.model

import com.ord.features.progress.model.enums.AchievementPeriod
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

@DisplayName("StreakSummary and AchievementPeriod")
class StreakSummaryTest {
    private val today = LocalDate.of(2026, 11, 28)

    @Nested
    @DisplayName("StreakSummary.calculate")
    inner class Streak {
        @Test
        fun `no activity means no streak`() {
            StreakSummary.calculate(emptyList(), today) shouldBe
                StreakSummary(current = 0, longest = 0, activeToday = false)
        }

        @Test
        fun `consecutive days up to today count as the current streak`() {
            val days = listOf(today, today.minusDays(1), today.minusDays(2))

            StreakSummary.calculate(days, today) shouldBe StreakSummary(current = 3, longest = 3, activeToday = true)
        }

        @Test
        fun `a streak that ended yesterday is still current`() {
            val days = listOf(today.minusDays(1), today.minusDays(2))

            StreakSummary.calculate(days, today) shouldBe StreakSummary(current = 2, longest = 2, activeToday = false)
        }

        @Test
        fun `a streak that ended before yesterday is broken`() {
            val days = listOf(today.minusDays(2), today.minusDays(3))

            StreakSummary.calculate(days, today) shouldBe StreakSummary(current = 0, longest = 2, activeToday = false)
        }

        @Test
        fun `the longest streak is remembered after a gap`() {
            val days = listOf(today, today.minusDays(5), today.minusDays(6), today.minusDays(7), today.minusDays(8))

            StreakSummary.calculate(days, today) shouldBe StreakSummary(current = 1, longest = 4, activeToday = true)
        }
    }

    @Nested
    @DisplayName("AchievementPeriod")
    inner class Period {
        @Test
        fun `day key is the ISO date`() {
            AchievementPeriod.DAY.keyFor(today) shouldBe "2026-11-28"
        }

        @Test
        fun `week key is the ISO week`() {
            AchievementPeriod.WEEK.keyFor(today) shouldBe "2026-W48"
        }

        @Test
        fun `week key uses the week based year around new year`() {
            AchievementPeriod.WEEK.keyFor(LocalDate.of(2027, 1, 1)) shouldBe "2026-W53"
        }

        @Test
        fun `week range runs from Monday to Sunday`() {
            val range = AchievementPeriod.WEEK.rangeFor(today)

            range.start shouldBe LocalDate.of(2026, 11, 23)
            range.endInclusive shouldBe LocalDate.of(2026, 11, 29)
        }
    }
}
