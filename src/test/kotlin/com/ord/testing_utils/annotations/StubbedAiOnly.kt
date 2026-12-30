package com.ord.testing_utils.annotations

import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable

/** For tests that need a forced AI failure or an exact score, which the real AI cannot be told to give. */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@DisabledIfEnvironmentVariable(
    named = "INTEGRATION_TESTS",
    matches = "true",
    disabledReason = "Depends on markers understood only by the AI stub"
)
annotation class StubbedAiOnly
