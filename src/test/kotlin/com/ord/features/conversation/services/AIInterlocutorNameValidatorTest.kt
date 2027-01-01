package com.ord.features.conversation.services

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("AIInterlocutorNameValidator")
class AIInterlocutorNameValidatorTest {
    @Test
    fun `rejects duplicate full name`() {
        val recent = listOf("Lucy Bennett")

        AIInterlocutorNameValidator.isAcceptable("Lucy Bennett", recent) shouldBe false
    }

    @Test
    fun `rejects duplicate surname`() {
        val recent = listOf("Lucy Bennett")

        AIInterlocutorNameValidator.isAcceptable("Oliver Bennett", recent) shouldBe false
    }

    @Test
    fun `accepts unique surname`() {
        val recent = listOf("Lucy Bennett", "Miles Carter")

        AIInterlocutorNameValidator.isAcceptable("Maya Sullivan", recent) shouldBe true
    }

    @Test
    fun `extractSurname ignores titles`() {
        AIInterlocutorNameValidator.extractSurname("Dr. Sarah Johnson") shouldBe "Johnson"
    }
}