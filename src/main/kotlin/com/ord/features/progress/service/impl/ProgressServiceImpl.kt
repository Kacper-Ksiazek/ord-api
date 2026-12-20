package com.ord.features.progress.service.impl

import com.ord.config.ProgressConfig
import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.security.UserRepository
import com.ord.core.user.model.UserDTO
import com.ord.features.game.model.finished_game.FinishedGameEntity
import com.ord.features.progress.model.LevelProgress
import com.ord.features.progress.model.StreakSummary
import com.ord.features.progress.model.dto.AchievementProgress
import com.ord.features.progress.model.dto.ActivityEventResponse
import com.ord.features.progress.model.dto.MasteryOverview
import com.ord.features.progress.model.dto.ProgressOverviewResponse
import com.ord.features.progress.model.dto.StreakDay
import com.ord.features.progress.model.dto.StreakOverview
import com.ord.features.progress.model.dto.XpOverview
import com.ord.features.progress.model.enums.AchievementDefinition
import com.ord.features.progress.model.enums.AchievementPeriod
import com.ord.features.progress.model.enums.ActivityEventKind
import com.ord.features.progress.model.gameXp
import com.ord.features.progress.repository.ProgressRepository
import com.ord.features.progress.service.ProgressService
import com.ord.shared.api.dto.responses.PaginatedDataResponse
import com.ord.shared.api.dto.responses.PaginationData
import org.springframework.stereotype.Service
import org.springframework.transaction.reactive.TransactionalOperator
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.*

@Service
class ProgressServiceImpl(
    private val progressRepository: ProgressRepository,
    private val userRepository: UserRepository,
    private val transactionalOperator: TransactionalOperator,
) : ProgressService {
    override fun recordWordAdded(
        wordId: UUID,
        userId: UUID,
        language: LanguageName,
        sourceWord: String,
    ): Mono<Void> {
        return recordEvent(
            userId = userId,
            language = language,
            kind = ActivityEventKind.WORD_ADDED,
            sourceId = wordId,
            xp = ProgressConfig.Xp.WORD_ADDED,
            metadata = mapOf("wordId" to wordId, "sourceWord" to sourceWord),
        )
    }

    override fun recordWordMastered(
        wordId: UUID,
        userId: UUID,
        language: LanguageName,
        sourceWord: String,
        reviews: Int,
        days: Long,
    ): Mono<Void> {
        return recordEvent(
            userId = userId,
            language = language,
            kind = ActivityEventKind.WORD_MASTERED,
            sourceId = wordId,
            xp = ProgressConfig.Xp.WORD_MASTERED,
            metadata = mapOf("wordId" to wordId, "sourceWord" to sourceWord, "reviews" to reviews, "days" to days),
        )
    }

    override fun recordGameCompleted(game: FinishedGameEntity): Mono<Void> {
        return recordEvent(
            userId = game.userId,
            language = game.language,
            kind = ActivityEventKind.GAME_COMPLETED,
            sourceId = game.id ?: error("Finished game must be saved before it is rewarded"),
            xp = gameXp(grade = game.grade, difficulty = game.difficulty, score = game.score),
            metadata = mapOf(
                "gameType" to game.type,
                "grade" to game.grade,
                "difficulty" to game.difficulty,
                "accuracy" to game.accuracy,
                "score" to game.score,
            ),
        )
    }

    override fun getOverview(user: UserDTO): Mono<ProgressOverviewResponse> {
        val zone = zoneOf(user.timezone)
        val now = Instant.now()
        val today = now.atZone(zone).toLocalDate()
        val language = user.selectedLearningLanguage ?: return Mono.just(emptyOverview(today))

        val week = AchievementPeriod.WEEK.rangeFor(today)

        // One query after another: the request holds a single pooled connection.
        return progressRepository.loadXpTotals(user.id, language, today)
            .flatMap { xpTotals ->
                progressRepository.loadXpPerDay(user.id, language).collectList()
                    .flatMap { xpPerDay ->
                        progressRepository.loadMastery(user.id, language, now)
                            .flatMap { mastery ->
                                progressRepository
                                    .countEvents(user.id, language, ActivityEventKind.WORD_MASTERED, week.start, week.endInclusive)
                                    .flatMap { masteredThisWeek ->
                                        achievementsProgress(user.id, language, today, zone)
                                            .map { achievements ->
                                                buildOverview(
                                                    today = today,
                                                    xpTotals = xpTotals,
                                                    xpPerDay = xpPerDay,
                                                    mastery = mastery,
                                                    masteredThisWeek = masteredThisWeek,
                                                    achievements = achievements,
                                                )
                                            }
                                    }
                            }
                    }
            }
    }

    override fun getEvents(
        user: UserDTO,
        page: Int,
        perPage: Int,
    ): Mono<PaginatedDataResponse<ActivityEventResponse>> {
        val language = user.selectedLearningLanguage
            ?: return Mono.just(emptyEventsPage(page = page, perPage = perPage))

        return progressRepository.loadFeed(user.id, language, limit = perPage, offset = page.toLong() * perPage)
            .collectList()
            .flatMap { events ->
                progressRepository.countFeed(user.id, language)
                    .map { total ->
                        PaginatedDataResponse(
                            data = events,
                            pagination = PaginationData(
                                page = page,
                                perPage = perPage,
                                totalResults = total,
                                resultsOnCurrentPage = events.size,
                            ),
                        )
                    }
            }
    }

    /**
     * Inserts the event and, when it is new, checks the goals it counts towards.
     * Everything runs in one transaction, so a goal bonus never exists without its goal row.
     */
    private fun recordEvent(
        userId: UUID,
        language: LanguageName,
        kind: ActivityEventKind,
        sourceId: UUID,
        xp: Int,
        metadata: Map<String, Any?>,
    ): Mono<Void> {
        return userRepository.findById(userId)
            .map { zoneOf(it.timezone) }
            .defaultIfEmpty(ZoneId.of("UTC"))
            .flatMap { zone ->
                val localDate = Instant.now().atZone(zone).toLocalDate()
                progressRepository
                    .lockProgress(userId, language)
                    .then(progressRepository.insertEvent(userId, language, kind, sourceId, xp, metadata, localDate))
                    .filter { inserted -> inserted }
                    .flatMap { unlockAchievements(userId, language, kind, localDate, zone) }
            }
            .`as`(transactionalOperator::transactional)
            .then()
    }

    private fun unlockAchievements(
        userId: UUID,
        language: LanguageName,
        metric: ActivityEventKind,
        localDate: LocalDate,
        zone: ZoneId,
    ): Mono<Void> {
        return Flux.fromIterable(AchievementDefinition.forMetric(metric))
            .concatMap { definition ->
                val range = definition.period.rangeFor(localDate)
                val periodKey = definition.period.keyFor(localDate)

                countGoalProgress(userId, language, definition, range, zone)
                    .filter { count -> count >= definition.target }
                    .flatMap { progressRepository.insertAchievement(userId, language, definition.name, periodKey) }
                    .flatMap { achievementId ->
                        progressRepository.insertEvent(
                            userId = userId,
                            language = language,
                            kind = ActivityEventKind.ACHIEVEMENT_UNLOCKED,
                            sourceId = achievementId,
                            xp = definition.xpBonus,
                            metadata = mapOf(
                                "code" to definition.name,
                                "period" to definition.period,
                                "periodKey" to periodKey,
                            ),
                            localDate = localDate,
                        )
                    }
            }
            .then()
    }

    /** Added words are counted from the words that still exist, so add-and-delete cannot farm a goal. */
    private fun countGoalProgress(
        userId: UUID,
        language: LanguageName,
        definition: AchievementDefinition,
        range: ClosedRange<LocalDate>,
        zone: ZoneId,
    ): Mono<Int> {
        return when (definition.metric) {
            ActivityEventKind.WORD_ADDED ->
                progressRepository.countWords(
                    userId = userId,
                    language = language,
                    from = range.start.atStartOfDay(zone).toInstant(),
                    toExclusive = range.endInclusive.plusDays(1).atStartOfDay(zone).toInstant(),
                )

            else ->
                progressRepository.countEvents(userId, language, definition.metric, range.start, range.endInclusive)
        }
    }

    private fun achievementsProgress(
        userId: UUID,
        language: LanguageName,
        today: LocalDate,
        zone: ZoneId,
    ): Mono<List<AchievementProgress>> {
        val periodKeys = AchievementPeriod.entries.map { it.keyFor(today) }.toSet()

        return progressRepository.findUnlockedAchievements(userId, language, periodKeys)
            .collectList()
            .flatMap { unlocked ->
                Flux.fromIterable(AchievementDefinition.entries)
                    .concatMap { definition ->
                        val range = definition.period.rangeFor(today)
                        val periodKey = definition.period.keyFor(today)

                        countGoalProgress(userId, language, definition, range, zone)
                            .map { count ->
                                AchievementProgress(
                                    code = definition.name,
                                    period = definition.period,
                                    progress = minOf(count, definition.target),
                                    target = definition.target,
                                    xpBonus = definition.xpBonus,
                                    unlockedAt = unlocked
                                        .firstOrNull { it.code == definition.name && it.periodKey == periodKey }
                                        ?.unlockedAt,
                                )
                            }
                    }
                    .collectList()
            }
    }

    private fun buildOverview(
        today: LocalDate,
        xpTotals: ProgressRepository.XpTotals,
        xpPerDay: List<ProgressRepository.DayXp>,
        mastery: ProgressRepository.MasterySnapshot,
        masteredThisWeek: Int,
        achievements: List<AchievementProgress>,
    ): ProgressOverviewResponse {
        val level = LevelProgress.fromTotalXp(xpTotals.total)
        val streak = StreakSummary.calculate(xpPerDay.map { it.date }, today)
        val xpByDate = xpPerDay.associate { it.date to it.xp }

        return ProgressOverviewResponse(
            xp = XpOverview(
                total = xpTotals.total,
                today = xpTotals.today,
                level = level.level,
                xpIntoLevel = level.xpIntoLevel,
                xpForNextLevel = level.xpForNextLevel,
            ),
            streak = StreakOverview(
                current = streak.current,
                longest = streak.longest,
                activeToday = streak.activeToday,
                lastDays = lastDays(today) { xpByDate[it] ?: 0 },
            ),
            mastery = MasteryOverview(
                distribution = mastery.distribution,
                dueToday = mastery.due,
                masteredTotal = mastery.distribution.last(),
                masteredThisWeek = masteredThisWeek,
            ),
            achievements = achievements,
        )
    }

    private fun emptyOverview(today: LocalDate): ProgressOverviewResponse {
        val level = LevelProgress.fromTotalXp(0)
        return ProgressOverviewResponse(
            xp = XpOverview(
                total = 0,
                today = 0,
                level = level.level,
                xpIntoLevel = level.xpIntoLevel,
                xpForNextLevel = level.xpForNextLevel,
            ),
            streak = StreakOverview(
                current = 0,
                longest = 0,
                activeToday = false,
                lastDays = lastDays(today) { 0 },
            ),
            mastery = MasteryOverview(
                distribution = List(6) { 0 },
                dueToday = 0,
                masteredTotal = 0,
                masteredThisWeek = 0,
            ),
            achievements = AchievementDefinition.entries.map {
                AchievementProgress(
                    code = it.name,
                    period = it.period,
                    progress = 0,
                    target = it.target,
                    xpBonus = it.xpBonus,
                    unlockedAt = null,
                )
            },
        )
    }

    private fun emptyEventsPage(page: Int, perPage: Int) = PaginatedDataResponse<ActivityEventResponse>(
        data = emptyList(),
        pagination = PaginationData(page = page, perPage = perPage, totalResults = 0, resultsOnCurrentPage = 0),
    )

    private fun lastDays(today: LocalDate, xpOf: (LocalDate) -> Int): List<StreakDay> {
        return (ProgressConfig.STREAK_WINDOW_DAYS - 1 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            StreakDay(date = date.toString(), xp = xpOf(date))
        }
    }

    private fun zoneOf(timezone: String): ZoneId = runCatching { ZoneId.of(timezone) }.getOrDefault(ZoneId.of("UTC"))
}
