package com.ord.architecture

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readText
import kotlin.io.path.relativeTo

/**
 * Keeps `docs/ai-rules/` and the tests that enforce it in sync, in both directions, so a rule
 * cannot claim enforcement it lost and a test cannot enforce a rule the docs no longer describe.
 */
@DisplayName("- Architecture: AI rules stay in sync with their tests")
class TestAiRulesSync {

    @Test
    @DisplayName("Every enforced rule file exists and names its enforcing tests under '## Enforced by'")
    fun enforcedRulesPointAtTheirTests() {
        val problems = AiRule.entries.flatMap { rule ->
            val file = RULES_DIR.resolve(rule.path)
            if (!file.exists()) return@flatMap listOf("${rule.path}: file does not exist")

            val section = enforcedBySection(file.readText())
                ?: return@flatMap listOf("${rule.path}: missing a '$ENFORCED_BY_HEADING' section")

            rule.enforcedBy
                .map { it.simpleName!! }
                .filterNot { it in section }
                .map { "${rule.path}: '$ENFORCED_BY_HEADING' does not mention $it" }
        }

        withClue("Rule docs out of sync with AiRule") {
            problems.shouldBeEmpty()
        }
    }

    @Test
    @DisplayName("Every rule file with an '## Enforced by' section is registered in AiRule")
    fun documentedEnforcementIsRegistered() {
        val registered = AiRule.entries.map { it.path }.toSet()

        val unregistered = Files.walk(RULES_DIR).use { paths ->
            paths.toList()
                .filter { it.extension == "md" && enforcedBySection(it.readText()) != null }
                .map { it.relativeTo(RULES_DIR).invariantSeparatorsPathString }
                .filterNot { it in registered }
                .sorted()
        }

        withClue("Rule docs that claim enforcement but are missing from AiRule") {
            unregistered.shouldBeEmpty()
        }
    }

    /** The last `## Enforced by` section: by convention it closes the file, after any examples quoting it. */
    private fun enforcedBySection(markdown: String): String? {
        val start = markdown.lastIndexOf("\n$ENFORCED_BY_HEADING").takeIf { it >= 0 } ?: return null
        val next = markdown.indexOf("\n## ", start + ENFORCED_BY_HEADING.length)
        return if (next < 0) markdown.substring(start) else markdown.substring(start, next)
    }

    companion object {
        private const val ENFORCED_BY_HEADING = "## Enforced by"

        /** Relative to the Maven module root, where surefire runs (as for `openapi.json`). */
        private val RULES_DIR: Path = Path.of("docs", "ai-rules")
    }
}
