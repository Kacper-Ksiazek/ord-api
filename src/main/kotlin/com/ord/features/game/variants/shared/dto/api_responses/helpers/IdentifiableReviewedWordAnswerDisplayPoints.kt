package com.ord.features.game.variants.shared.dto.api_responses.helpers

import com.ord.shared.utils.data_classes.Percentage
import kotlin.math.floor

/**
 * Adds per-answer [IdentifiableReviewedWordAnswer.pointsEarned] and [IdentifiableReviewedWordAnswer.maxPoints]
 * so row values sum to the game score from [calculatedWeightedModuleScore].
 */
fun Set<IdentifiableReviewedWordAnswer>.withDisplayPoints(gameMaxScore: Int): Set<IdentifiableReviewedWordAnswer> {
    if (isEmpty()) return this

    val sorted = this.sortedBy { it.id }
    val maxPointsPerAnswer = distributeMaxPointsPerAnswer(sorted.size, gameMaxScore)
    val targetTotal = this.calculatedWeightedModuleScore(
        gameMaxScore = gameMaxScore,
        moduleWeight = Percentage(100.0),
    )

    data class Slot(
        val answer: IdentifiableReviewedWordAnswer,
        val maxPoints: Int,
        val exactEarned: Double,
    )

    val slots = sorted.mapIndexed { index, answer ->
        val maxPoints = maxPointsPerAnswer[index]
        Slot(
            answer = answer,
            maxPoints = maxPoints,
            exactEarned = maxPoints * answer.score.wage,
        )
    }

    val earnedByIndex = slots.map { floor(it.exactEarned).toInt() }.toMutableList()
    var remainder = targetTotal - earnedByIndex.sum()

    val priorityOrder = slots.indices.sortedWith(
        compareByDescending<Int> { slots[it].exactEarned - floor(slots[it].exactEarned) }
            .thenBy { slots[it].answer.id },
    )

    if (remainder > 0) {
        priorityOrder.take(remainder).forEach { earnedByIndex[it]++ }
    } else if (remainder < 0) {
        priorityOrder.asReversed().take(-remainder).forEach { earnedByIndex[it]-- }
    }

    return slots.mapIndexed { index, slot ->
        slot.answer.copy(
            pointsEarned = earnedByIndex[index],
            maxPoints = slot.maxPoints,
        )
    }.toSet()
}

internal fun distributeMaxPointsPerAnswer(answerCount: Int, gameMaxScore: Int): IntArray {
    require(answerCount > 0) { "answerCount must be positive" }
    val base = gameMaxScore / answerCount
    val extra = gameMaxScore % answerCount
    return IntArray(answerCount) { index -> base + if (index < extra) 1 else 0 }
}