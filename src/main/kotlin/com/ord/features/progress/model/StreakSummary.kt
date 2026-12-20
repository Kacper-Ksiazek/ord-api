package com.ord.features.progress.model

import java.time.LocalDate

data class StreakSummary(
    val current: Int,
    val longest: Int,
    val activeToday: Boolean,
) {
    companion object {
        /**
         * @param activeDays days with XP above zero, in any order.
         * A streak that ended yesterday is still current, so the user can keep it alive until the day is over.
         */
        fun calculate(activeDays: Collection<LocalDate>, today: LocalDate): StreakSummary {
            val days = activeDays.toSortedSet()

            var longest = 0
            var run = 0
            var previous: LocalDate? = null
            for (day in days) {
                run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
                longest = maxOf(longest, run)
                previous = day
            }

            val activeToday = today in days
            var cursor = if (activeToday) today else today.minusDays(1)
            var current = 0
            while (cursor in days) {
                current++
                cursor = cursor.minusDays(1)
            }

            return StreakSummary(current = current, longest = longest, activeToday = activeToday)
        }
    }
}
