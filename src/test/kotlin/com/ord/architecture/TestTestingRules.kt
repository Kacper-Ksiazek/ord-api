package com.ord.architecture

import com.ord.AllTestsSuite
import com.ord.controllers.bases.ControllerTestBase
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaModifier
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.platform.commons.annotation.Testable
import org.junit.platform.suite.api.SelectClasses
import org.junit.platform.suite.api.SelectPackages
import org.junit.platform.suite.api.Suite

@DisplayName("- Architecture: test suite conventions")
class TestTestingRules {

    /** Concrete top-level test classes: they, or one of their @Nested classes, declare a test method. */
    private val testClasses: List<JavaClass> by lazy {
        ArchitectureClasses.tests
            .filter { javaClass -> javaClass.methods.any { it.isMetaAnnotatedWith(Testable::class.java) } }
            .map { it.topLevel }
            .distinct()
            .filterNot { JavaModifier.ABSTRACT in it.modifiers || it.isAnnotatedWith(Suite::class.java) }
            .sortedBy { it.name }
    }

    @Test
    @DisplayName("Every test class runs in CI through AllTestsSuite")
    fun everyTestIsSelectedByAllTestsSuite() {
        testClasses.shouldNotBeEmpty()

        val selectedPackages = AllTestsSuite::class.java.getAnnotation(SelectPackages::class.java).value.toList()
        val selectedClasses = AllTestsSuite::class.java.getAnnotation(SelectClasses::class.java).value
            .map { it.java.name }
            .toSet()

        val known = KnownViolations()

        val unselected = testClasses
            .filterNot { testClass ->
                testClass.name in selectedClasses ||
                    selectedPackages.any { testClass.packageName == it || testClass.packageName.startsWith("$it.") }
            }
            .filterNot { known.isKnown(it.name) }

        withClue("Test classes AllTestsSuite never runs (${AiRule.REGISTER_TESTS_INTO_SUITES.because})") {
            unselected.map { it.name }.shouldBeEmpty()
        }
        known.shouldHaveNoStaleEntries(AiRule.REGISTER_TESTS_INTO_SUITES)
    }

    @Test
    @DisplayName("Controller tests extend ControllerTestBase")
    fun controllerTestsExtendTheBase() {
        val standalone = testClasses
            .filter { it.packageName.startsWith("com.ord.controllers") }
            .filterNot { it.isAssignableTo(ControllerTestBase::class.java) }

        withClue("Controller tests that do not extend ControllerTestBase (${AiRule.EXTEND_CONTROLLER_TEST_BASE.because})") {
            standalone.map { it.name }.shouldBeEmpty()
        }
    }
}
