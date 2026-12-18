package com.ord.core.word.repositories.impl

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.word.models.word_progress.WordProgressEntity
import com.ord.core.word.repositories.WordProgressRepositoryCustomMethods
import com.ord.core.word.repositories.WordProgressWithWord
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate
import org.springframework.r2dbc.core.DatabaseClient
import org.springframework.stereotype.Repository
import reactor.core.publisher.Flux
import java.time.Instant
import java.util.*

@Repository
class WordProgressRepositoryCustomMethodsImpl(
    template: R2dbcEntityTemplate,
) : WordProgressRepositoryCustomMethods {
    private val databaseClient: DatabaseClient = template.databaseClient

    override fun findAllByOriginsAndUserId(
        origins: Set<String>,
        language: LanguageName,
        userId: UUID,
    ): Flux<WordProgressWithWord> {
        val selectQuery = """
            SELECT wp.id, wp.word_id, wp.user_id, wp.mastery_level, wp.correct_count, wp.incorrect_count,
                   wp.last_reviewed_at, wp.next_review_at, wp.mastered_at,
                   wp.created_at, wp.updated_at, w.source_word
            FROM word_progress wp
                INNER JOIN words w ON w.id = wp.word_id
            WHERE w.language = :language
              AND w.source_word = ANY(:origins)
              AND wp.user_id = :userId
            ORDER BY wp.id
            FOR UPDATE OF wp
        """

        return databaseClient.sql(selectQuery)
            .bind("language", language.name)
            .bind("origins", origins.toTypedArray())
            .bind("userId", userId)
            .map { row ->
                WordProgressWithWord(
                    progress = WordProgressEntity(
                        id = row.get("id", UUID::class.java)!!,
                        wordId = row.get("word_id", UUID::class.java)!!,
                        userId = userId,
                        masteryLevel = row.get("mastery_level", Int::class.javaObjectType)!!,
                        correctCount = row.get("correct_count", Int::class.javaObjectType)!!,
                        incorrectCount = row.get("incorrect_count", Int::class.javaObjectType)!!,
                        lastReviewedAt = row.get("last_reviewed_at", Instant::class.java),
                        nextReviewAt = row.get("next_review_at", Instant::class.java)!!,
                        masteredAt = row.get("mastered_at", Instant::class.java),
                        createdAt = row.get("created_at", Instant::class.java)!!,
                        updatedAt = row.get("updated_at", Instant::class.java)!!,
                    ),
                    sourceWord = row.get("source_word", String::class.java)!!,
                )
            }
            .all()
    }
}
