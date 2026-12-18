package com.ord.core.word.models.word_progress

import com.ord.config.GamesConfig
import com.ord.shared.models.IdentifiableUserResource
import org.springframework.data.annotation.Id
import org.springframework.data.relational.core.mapping.Table
import java.time.Instant
import java.util.*

@Table("word_progress")
data class WordProgressEntity(
    @Id
    override val id: UUID? = null,

    val wordId: UUID,

    override val userId: UUID,

    var masteryLevel: Int = 0,
    var correctCount: Int = 0,
    var incorrectCount: Int = 0,
    var lastReviewedAt: Instant? = null,
    var nextReviewAt: Instant = Instant.now(),
    var masteredAt: Instant? = null,

    val createdAt: Instant = Instant.now(),
    var updatedAt: Instant = Instant.now(),
) : IdentifiableUserResource {
    fun isMastered(): Boolean = masteryLevel >= GamesConfig.WordMastery.MAX_LEVEL

    fun isDue(now: Instant = Instant.now()): Boolean = !nextReviewAt.isAfter(now)

    /** Due and still worth practising: mastered words are not offered for review. */
    fun needsReview(now: Instant = Instant.now()): Boolean = !isMastered() && isDue(now)
}
