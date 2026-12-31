package com.ord.features.conversation.services

import com.ord.core.user.model.enums.Gender
import com.ord.features.conversation.api.facades.helpers.ai_responses.GeneratedAIInterlocutorData

/**
 * Test helper: with the stub LLM, names are deterministic per avatar gender so we can assert pairing behavior.
 */
object AIInterlocutorGenderConsistency {
    private const val STUB_MALE_NAME = "James Mitchell"
    private const val STUB_FEMALE_NAME = "Imogen Fletcher"

    fun assertStubbedNameMatchesAvatarGender(interlocutor: GeneratedAIInterlocutorData) {
        val expectedName = when (interlocutor.avatarId.gender) {
            Gender.MALE -> STUB_MALE_NAME
            Gender.FEMALE -> STUB_FEMALE_NAME
        }
        check(interlocutor.name == expectedName) {
            "Expected name '$expectedName' for avatar gender ${interlocutor.avatarId.gender}, got '${interlocutor.name}'"
        }
    }
}