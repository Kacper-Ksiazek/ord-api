package com.ord.features.conversation.repositories.impl

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.conversation.models.conversation.enums.ConversationType
import com.ord.features.conversation.repositories.InterlocutorGenerationSessionRepository
import com.ord.shared.utils.OrdJsonMapper
import io.r2dbc.postgresql.codec.Json
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate
import org.springframework.stereotype.Repository
import reactor.core.publisher.Mono
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Repository
class InterlocutorGenerationSessionRepositoryImpl(
    private val template: R2dbcEntityTemplate,
) : InterlocutorGenerationSessionRepository {

    private val jsonMapper = OrdJsonMapper.instance

    override fun findAvatarIdsIfFresh(
        userId: UUID,
        language: LanguageName,
        conversationType: ConversationType,
        accessedAfter: Instant,
    ): Mono<Set<String>> {
        val sql = """
            SELECT avatar_ids, last_accessed_at
            FROM interlocutor_generation_sessions
            WHERE user_id = :userId
              AND language = :language::language_name
              AND conversation_type = :conversationType::conversation_type
        """.trimIndent()

        return template.databaseClient
            .sql(sql)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("conversationType", conversationType.name)
            .map { row, _ ->
                val lastAccessed = row.get("last_accessed_at", OffsetDateTime::class.java)!!.toInstant()
                val json = row.get("avatar_ids", Json::class.java)!!.asString()
                lastAccessed to parseAvatarIds(json)
            }
            .one()
            .flatMap { (lastAccessed, avatarIds) ->
                if (lastAccessed.isBefore(accessedAfter)) {
                    deleteSession(userId, language, conversationType).thenReturn(emptySet())
                } else {
                    Mono.just(avatarIds)
                }
            }
            .defaultIfEmpty(emptySet())
    }

    override fun saveAvatarIds(
        userId: UUID,
        language: LanguageName,
        conversationType: ConversationType,
        avatarIds: Collection<String>,
        lastAccessedAt: Instant,
    ): Mono<Void> {
        val json = Json.of(jsonMapper.writeValueAsString(avatarIds.toList()))
        val sql = """
            INSERT INTO interlocutor_generation_sessions (
                user_id,
                language,
                conversation_type,
                avatar_ids,
                last_accessed_at
            ) VALUES (
                :userId,
                :language::language_name,
                :conversationType::conversation_type,
                :avatarIds::jsonb,
                :lastAccessedAt
            )
            ON CONFLICT (user_id, language, conversation_type)
            DO UPDATE SET
                avatar_ids = EXCLUDED.avatar_ids,
                last_accessed_at = EXCLUDED.last_accessed_at
        """.trimIndent()

        return template.databaseClient
            .sql(sql)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("conversationType", conversationType.name)
            .bind("avatarIds", json)
            .bind("lastAccessedAt", OffsetDateTime.ofInstant(lastAccessedAt, ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .then()
    }

    private fun deleteSession(
        userId: UUID,
        language: LanguageName,
        conversationType: ConversationType,
    ): Mono<Void> {
        val sql = """
            DELETE FROM interlocutor_generation_sessions
            WHERE user_id = :userId
              AND language = :language::language_name
              AND conversation_type = :conversationType::conversation_type
        """.trimIndent()

        return template.databaseClient
            .sql(sql)
            .bind("userId", userId)
            .bind("language", language.name)
            .bind("conversationType", conversationType.name)
            .fetch()
            .rowsUpdated()
            .then()
    }

  private fun parseAvatarIds(json: String): Set<String> {
        val list = jsonMapper.readValue(json, Array<String>::class.java)
        return list.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
    }
}