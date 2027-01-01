package com.ord.features.conversation.services

import com.ord.core.user.model.enums.Gender
import kotlin.random.Random

/**
 * Picks a culturally neutral fallback name when the LLM keeps duplicating recent names.
 */
object AIInterlocutorFallbackNamePicker {
    private val maleNames = listOf(
        "Ethan Brooks",
        "Noah Rivera",
        "Liam Foster",
        "Mason Cole",
        "Julian Price",
        "Adrian Hayes",
        "Caleb Turner",
        "Owen Dalton",
        "Felix Grant",
        "Marcus Hale",
    )

    private val femaleNames = listOf(
        "Clara Simmons",
        "Hazel Monroe",
        "Nora Whitfield",
        "Stella Pierce",
        "Violet Lang",
        "Elise Hammond",
        "Mira Lawson",
        "Tessa Cole",
        "Iris Marlow",
        "Gemma Archer",
    )

    fun pick(gender: Gender, recentNames: Collection<String>, random: Random = Random.Default): String {
        val pool = when (gender) {
            Gender.MALE -> maleNames
            Gender.FEMALE -> femaleNames
        }.shuffled(random)

        val acceptable = pool.firstOrNull { AIInterlocutorNameValidator.isAcceptable(it, recentNames) }
        return acceptable ?: "${pool.first()} ${random.nextInt(100, 999)}"
    }
}