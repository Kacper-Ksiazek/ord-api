package com.ord.features.progress.repository

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.progress.model.dto.ActivityEventResponse
import com.ord.features.progress.model.enums.ActivityEventKind
import com.ord.shared.utils.OrdJsonMapper
import io.r2dbc.postgresql.codec.Json
import io.r2dbc.spi.Readable
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate
import org.springframework.stereotype.Repository
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import tools.jackson.core.type.TypeReference
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.*

@Repository
class ProgressRepository(
    template: R2dbcEntityTemplate,
) {
    private val databaseClient = template.databaseClient

    /** @return true when the event was inserted, false when the same source was already rewarded. */
    fun insertEvent(
        userId: UUID,
        language: LanguageName,
        kind: ActivityEventKind,
        sourceId: UUID,
        xp: Int,
        metadata: Map<String, Any?>,
        localDate: LocalDate,
    ): Mono<Boolean> {
        val query = """
            INSERT INTO activity_events (user_id, language, kind, source_id, xp, metadata, local_date)
            VALUES (:userId, :language, :kind, :sourceId, :xp, :metadata, :localDate)
            ON CONFLICT (kind, source_id) DO NOTHING
            RETURNING id
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("kind", kind.name)
            .bind("sourceId", sourceId)
            .bind("xp", xp)
            .bind("metadata", Json.of(OrdJsonMapper.instance.writeValueAsString(metadata)))
            .bind("localDate", localDate)
            .map { row -> row.get("id", UUID::class.java)!! }
            .one()
            .hasElement()
    }

    /** @return the id of the new row, or empty when the achievement was already unlocked in this period. */
    fun insertAchievement(
        userId: UUID,
        language: LanguageName,
        code: String,
        periodKey: String,
    ): Mono<UUID> {
        val query = """
            INSERT INTO user_achievements (user_id, language, code, period_key)
            VALUES (:userId, :language, :code, :periodKey)
            ON CONFLICT (user_id, language, code, period_key) DO NOTHING
            RETURNING id
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("code", code)
            .bind("periodKey", periodKey)
            .map { row -> row.get("id", UUID::class.java)!! }
            .one()
    }

    fun findUnlockedAchievements(
        userId: UUID,
        language: LanguageName,
        periodKeys: Set<String>,
    ): Flux<UnlockedAchievement> {
        val query = """
            SELECT code, period_key, unlocked_at
            FROM user_achievements
            WHERE user_id = :userId AND language = :language AND period_key = ANY(:periodKeys)
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("periodKeys", periodKeys.toTypedArray())
            .map { row ->
                UnlockedAchievement(
                    code = row.get("code", String::class.java)!!,
                    periodKey = row.get("period_key", String::class.java)!!,
                    unlockedAt = row.get("unlocked_at", Instant::class.java)!!,
                )
            }
            .all()
    }

    fun countEvents(
        userId: UUID,
        language: LanguageName,
        kind: ActivityEventKind,
        from: LocalDate,
        to: LocalDate,
    ): Mono<Int> {
        val query = """
            SELECT COUNT(*) AS cnt
            FROM activity_events
            WHERE user_id = :userId AND language = :language AND kind = :kind
              AND local_date BETWEEN :from AND :to
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("kind", kind.name)
            .bind("from", from)
            .bind("to", to)
            .map { row -> row.get("cnt", Long::class.javaObjectType)!!.toInt() }
            .one()
    }

    /** Words that still exist and were created on a local day inside the range. Deleted words do not count. */
    fun countWords(
        userId: UUID,
        language: LanguageName,
        from: LocalDate,
        to: LocalDate,
        zone: ZoneId,
    ): Mono<Int> {
        val query = """
            SELECT COUNT(*) AS cnt
            FROM words
            WHERE user_id = :userId AND language = :language
              AND (created_at AT TIME ZONE :zone)::date BETWEEN :from AND :to
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("zone", zone.id)
            .bind("from", from)
            .bind("to", to)
            .map { row -> row.get("cnt", Long::class.javaObjectType)!!.toInt() }
            .one()
    }

    /**
     * Serializes everything that records progress for one user and language until the transaction ends.
     * Without it two parallel requests both count only their own uncommitted event and miss a goal.
     */
    fun lockProgress(userId: UUID, language: LanguageName): Mono<Void> {
        return databaseClient.sql("SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))")
            .bind("key", "progress:$userId:${language.name}")
            .fetch()
            .rowsUpdated()
            .then()
    }

    fun loadXpTotals(userId: UUID, language: LanguageName, today: LocalDate): Mono<XpTotals> {
        val query = """
            SELECT COALESCE(SUM(xp), 0) AS total,
                   COALESCE(SUM(xp) FILTER (WHERE local_date = :today), 0) AS today
            FROM activity_events
            WHERE user_id = :userId AND language = :language
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("today", today)
            .map { row ->
                XpTotals(
                    total = row.get("total", Long::class.javaObjectType)!!.toInt(),
                    today = row.get("today", Long::class.javaObjectType)!!.toInt(),
                )
            }
            .one()
    }

    /** Local days on which any XP was earned, with the XP of that day. */
    fun loadXpPerDay(userId: UUID, language: LanguageName): Flux<DayXp> {
        val query = """
            SELECT local_date, SUM(xp) AS xp
            FROM activity_events
            WHERE user_id = :userId AND language = :language
            GROUP BY local_date
            HAVING SUM(xp) > 0
            ORDER BY local_date
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .map { row ->
                DayXp(
                    date = row.get("local_date", LocalDate::class.java)!!,
                    xp = row.get("xp", Long::class.javaObjectType)!!.toInt(),
                )
            }
            .all()
    }

    fun loadMastery(userId: UUID, language: LanguageName, dueBefore: Instant): Mono<MasterySnapshot> {
        val levelColumns = (0..5).joinToString(", ") { level ->
            "COUNT(*) FILTER (WHERE wp.mastery_level = $level) AS level_$level"
        }
        val query = """
            SELECT $levelColumns,
                   COUNT(*) FILTER (WHERE wp.next_review_at < :dueBefore) AS due
            FROM word_progress wp
                INNER JOIN words w ON w.id = wp.word_id
            WHERE wp.user_id = :userId AND w.language = :language
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("dueBefore", dueBefore)
            .map { row ->
                MasterySnapshot(
                    distribution = (0..5).map { row.get("level_$it", Long::class.javaObjectType)!!.toInt() },
                    due = row.get("due", Long::class.javaObjectType)!!.toInt(),
                )
            }
            .one()
    }

    /**
     * Newest first. Words added on the same local day collapse into one item, otherwise adding a batch of
     * words would flood the feed.
     */
    fun loadFeed(userId: UUID, language: LanguageName, limit: Int, offset: Long): Flux<ActivityEventResponse> {
        val query = """
            $FEED_CTE
            SELECT id, kind, xp, metadata, at
            FROM feed
            ORDER BY at DESC, id
            LIMIT :limit OFFSET :offset
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("limit", limit)
            .bind("offset", offset)
            .map { row -> mapFeedItem(row) }
            .all()
    }

    fun countFeed(userId: UUID, language: LanguageName): Mono<Long> {
        val query = """
            $FEED_CTE
            SELECT COUNT(*) AS cnt FROM feed
        """

        return databaseClient.sql(query)
            .bind("userId", userId)
            .bind("language", language.name)
            .map { row -> row.get("cnt", Long::class.javaObjectType)!! }
            .one()
    }

    private fun mapFeedItem(row: Readable): ActivityEventResponse {
        val metadataJson = row.get("metadata", Json::class.java)!!.asString()
        return ActivityEventResponse(
            id = row.get("id", String::class.java)!!,
            kind = ActivityEventKind.valueOf(row.get("kind", String::class.java)!!),
            xp = row.get("xp", Int::class.javaObjectType)!!,
            metadata = OrdJsonMapper.instance.readValue(metadataJson, METADATA_TYPE),
            at = row.get("at", Instant::class.java)!!,
        )
    }

    data class UnlockedAchievement(val code: String, val periodKey: String, val unlockedAt: Instant)

    data class XpTotals(val total: Int, val today: Int)

    data class DayXp(val date: LocalDate, val xp: Int)

    data class MasterySnapshot(val distribution: List<Int>, val due: Int)

    private companion object {
        val METADATA_TYPE = object : TypeReference<Map<String, Any?>>() {}

        val FEED_CTE = """
            WITH feed AS (
                SELECT id::text AS id, kind::text AS kind, xp, metadata, created_at AS at
                FROM activity_events
                WHERE user_id = :userId AND language = :language AND kind <> 'WORD_ADDED'

                UNION ALL

                SELECT 'word-added-' || local_date::text AS id,
                       'WORD_ADDED' AS kind,
                       0 AS xp,
                       jsonb_build_object(
                           'count', COUNT(*),
                           -- "1 : 3" keeps the spaces: a glued ":3" would be parsed as a named parameter
                           'words', (array_agg(metadata ->> 'sourceWord' ORDER BY created_at DESC))[1 : 3]
                       ) AS metadata,
                       MAX(created_at) AS at
                FROM activity_events
                WHERE user_id = :userId AND language = :language AND kind = 'WORD_ADDED'
                  -- the ledger keeps the event of a deleted word, the feed must not show it
                  AND EXISTS (SELECT 1 FROM words w WHERE w.id = source_id)
                GROUP BY local_date
            )
        """
    }
}
