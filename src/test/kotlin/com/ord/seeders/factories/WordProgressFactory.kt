package com.ord.seeders.factories

import com.ord.core.word.models.word_progress.WordProgressEntity
import com.ord.seeders.factories.bases.FactoryBase
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.*

@Component
class WordProgressFactory : FactoryBase() {
    fun mockEntity(
        wordId: UUID,
        userId: UUID,
        masteryLevel: Int = 0,
        nextReviewAt: Instant = Instant.now(),
        masteredAt: Instant? = null,
    ): WordProgressEntity {
        return WordProgressEntity(
            wordId = wordId,
            userId = userId,
            masteryLevel = masteryLevel,
            nextReviewAt = nextReviewAt,
            masteredAt = masteredAt,
        )
    }
}
