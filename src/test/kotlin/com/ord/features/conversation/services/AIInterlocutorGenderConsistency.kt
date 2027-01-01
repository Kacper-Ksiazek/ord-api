package com.ord.features.conversation.services

import com.ord.core.user.model.enums.Gender
import com.ord.features.conversation.api.facades.helpers.ai_responses.GeneratedAIInterlocutorData

/** Test helper: stubbed interlocutor names must be non-empty and match avatar gender loosely. */
object AIInterlocutorGenderConsistency {
    private val femaleLeadingNames = setOf(
        "amara", "clara", "hazel", "nora", "stella", "violet", "elise", "mira", "tessa", "iris", "gemma", "lucy",
        "maya", "chloe", "imogen",
    )
    private val maleLeadingNames = setOf(
        "oliver", "ethan", "noah", "liam", "mason", "julian", "adrian", "caleb", "owen", "felix", "marcus", "miles",
        "james", "daniel", "arthur",
    )

    fun assertStubbedNameMatchesAvatarGender(interlocutor: GeneratedAIInterlocutorData) {
        val name = interlocutor.name.trim()
        check(name.isNotEmpty()) { "Interlocutor name must not be blank" }
        val first = name.substringBefore(" ").lowercase()
        when (interlocutor.avatarId.gender) {
            Gender.MALE -> check(first in maleLeadingNames || first !in femaleLeadingNames) {
                "Name '$name' does not look like a male name for ${interlocutor.avatarId}"
            }
            Gender.FEMALE -> check(first in femaleLeadingNames || first !in maleLeadingNames) {
                "Name '$name' does not look like a female name for ${interlocutor.avatarId}"
            }
        }
    }
}