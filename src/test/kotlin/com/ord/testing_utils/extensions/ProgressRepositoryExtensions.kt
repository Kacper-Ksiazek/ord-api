package com.ord.testing_utils.extensions

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.features.game.model.ongoing_game.enums.GameDifficulty
import com.ord.features.game.model.ongoing_game.enums.GameGrade
import com.ord.features.progress.model.dto.ActivityEventResponse
import com.ord.features.progress.model.enums.ActivityEventKind
import com.ord.features.progress.model.gameXp
import com.ord.features.progress.repository.ProgressRepository
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.*

fun ProgressRepository.feedOf(
    userId: UUID,
    language: LanguageName,
    kind: ActivityEventKind? = null,
): List<ActivityEventResponse> {
    val feed = loadFeed(userId, language, limit = 200, offset = 0).collectList().block()!!
    return if (kind == null) feed else feed.filter { it.kind == kind }
}

/**
 * Asserts that exactly one GAME_COMPLETED event exists and that its XP matches the game's grade and difficulty.
 * @param flawless true expects grade S, false expects any lower grade, null does not check the grade.
 */
fun ProgressRepository.assertGameCompletedEvent(
    userId: UUID,
    language: LanguageName,
    difficulty: GameDifficulty,
    flawless: Boolean? = null,
) {
    val events = feedOf(userId, language, ActivityEventKind.GAME_COMPLETED)
    events shouldHaveSize 1

    events.first().let {
        val grade = GameGrade.valueOf(it.metadata["grade"] as String)

        it.metadata["difficulty"] shouldBe difficulty.name
        it.xp shouldBe gameXp(grade = grade, difficulty = difficulty, score = (it.metadata["score"] as Number).toInt())
        it.xp shouldNotBe 0
        flawless?.let { expected -> (grade == GameGrade.S) shouldBe expected }
    }
}
