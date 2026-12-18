package com.ord.features.progress.model.enums

/**
 * Daily and weekly goals. Progress is the number of [metric] events inside the period; reaching [target]
 * unlocks the achievement once per period and pays [xpBonus].
 */
enum class AchievementDefinition(
    val period: AchievementPeriod,
    val metric: ActivityEventKind,
    val target: Int,
    val xpBonus: Int,
) {
    WORDS_ADDED_DAILY_10(AchievementPeriod.DAY, ActivityEventKind.WORD_ADDED, target = 10, xpBonus = 30),
    WORDS_MASTERED_DAILY_10(AchievementPeriod.DAY, ActivityEventKind.WORD_MASTERED, target = 10, xpBonus = 50),
    WORDS_ADDED_WEEKLY_50(AchievementPeriod.WEEK, ActivityEventKind.WORD_ADDED, target = 50, xpBonus = 50),
    WORDS_MASTERED_WEEKLY_30(AchievementPeriod.WEEK, ActivityEventKind.WORD_MASTERED, target = 30, xpBonus = 100);

    companion object {
        fun forMetric(metric: ActivityEventKind): List<AchievementDefinition> = entries.filter { it.metric == metric }
    }
}
