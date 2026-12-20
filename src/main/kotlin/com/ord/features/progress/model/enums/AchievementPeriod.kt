package com.ord.features.progress.model.enums

import com.ord.shared.annotations.ExportToOpenAPI
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

@ExportToOpenAPI
enum class AchievementPeriod {
    DAY,
    WEEK;

    /** Key identifying the period [date] belongs to, e.g. `2026-11-28` or `2026-W48`. */
    fun keyFor(date: LocalDate): String = when (this) {
        DAY -> date.toString()
        WEEK -> "%d-W%02d".format(date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))
    }

    /** First and last local day (inclusive) of the period [date] belongs to. */
    fun rangeFor(date: LocalDate): ClosedRange<LocalDate> = when (this) {
        DAY -> date..date
        WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))..
            date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    }
}
