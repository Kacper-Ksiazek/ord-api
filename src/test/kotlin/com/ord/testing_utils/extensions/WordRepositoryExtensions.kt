package com.ord.testing_utils.extensions

import com.ord.core.langugae_proficiency.model.enums.LanguageName
import com.ord.core.word.models.word_progress.WordProgressEntity
import com.ord.core.word.repositories.WordProgressRepository
import com.ord.features.game.variants.shared.dto.api_responses.helpers.IdentifiableReviewedWordAnswer
import com.ord.features.game.variants.shared.enums.WordAnswerScore
import com.ord.testing_utils.dto.AlteredWordProperAnswer
import io.kotest.matchers.maps.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.util.*

/**
 * A word that has never been reviewed is due, so one answer moves it exactly like this:
 * CORRECT -> level 1, HALF_CORRECT and INCORRECT -> level 0 (a fresh word has no level to lose).
 */
fun WordProgressEntity.assertReviewedOnceAs(score: WordAnswerScore) {
    masteryLevel shouldBe if (score == WordAnswerScore.CORRECT) 1 else 0
    correctCount shouldBe if (score == WordAnswerScore.INCORRECT) 0 else 1
    incorrectCount shouldBe if (score == WordAnswerScore.INCORRECT) 1 else 0
    lastReviewedAt.shouldNotBeNull()
}

fun WordProgressRepository.assertWordMasteryWasUpdatedProperly(
    words: Set<String>,
    language: LanguageName,
    userId: UUID,
    properAnswers: Set<IdentifiableReviewedWordAnswer>,
    alteredAnswers: Set<AlteredWordProperAnswer> = emptySet(),
) {
    val progressBySourceWord = findAllByOriginsAndUserId(
        origins = words,
        language = language,
        userId = userId,
    )
        .collectList()
        .block()!!
        .associateBy { it.sourceWord.lowercase() }

    progressBySourceWord shouldHaveSize words.size

    properAnswers.forEach {
        val correspondingAlteredAnswer: AlteredWordProperAnswer? = alteredAnswers.find { alteredAnswer ->
            alteredAnswer.questionId == it.id
        }

        progressBySourceWord[it.expectedAnswer.lowercase()].shouldNotBeNull().progress.assertReviewedOnceAs(it.score)

        if (correspondingAlteredAnswer != null) {
            correspondingAlteredAnswer.desiredScore shouldBe it.score
        }
    }
}
