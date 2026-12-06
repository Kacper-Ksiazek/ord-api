package com.ord.testing_utils.timing

import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.support.descriptor.ClassSource
import org.junit.platform.launcher.TestExecutionListener
import org.junit.platform.launcher.TestIdentifier
import org.junit.platform.launcher.TestPlan
import org.junit.platform.suite.api.Suite
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap

/**
 * Records wall-clock time per top-level test class (including class-level setup such as
 * Spring context and Testcontainers startup) and per test, which surefire XML reports
 * cannot attribute to a class in AllTestsSuite mode.
 *
 * Writes `target/surefire-reports/test-timings.csv` (per class) and
 * `target/surefire-reports/test-case-timings.csv` (per test); CI turns them into a job summary.
 * Registered via `META-INF/services/org.junit.platform.launcher.TestExecutionListener`.
 */
class TestClassTimingListener : TestExecutionListener {

    private data class ClassTiming(val startedAtNanos: Long, var durationMillis: Long = 0, var tests: Int = 0)

    private data class TestCaseTiming(val className: String, val name: String, val durationMillis: Long)

    private var testPlan: TestPlan? = null
    private val classTimings = ConcurrentHashMap<String, ClassTiming>()
    private val testStartedAtNanos = ConcurrentHashMap<String, Long>()
    private val testCaseTimings = mutableListOf<TestCaseTiming>()

    override fun testPlanExecutionStarted(testPlan: TestPlan) {
        this.testPlan = testPlan
    }

    override fun executionStarted(testIdentifier: TestIdentifier) {
        if (testIdentifier.isTest) {
            testStartedAtNanos[testIdentifier.uniqueId] = System.nanoTime()
            return
        }
        val className = topLevelTestClassName(testIdentifier) ?: return
        classTimings.putIfAbsent(className, ClassTiming(System.nanoTime()))
    }

    override fun executionFinished(testIdentifier: TestIdentifier, testExecutionResult: TestExecutionResult) {
        val now = System.nanoTime()
        if (testIdentifier.isTest) {
            recordTestCase(testIdentifier, now)
            return
        }
        val className = topLevelTestClassName(testIdentifier) ?: return
        classTimings[className]?.let { it.durationMillis = (now - it.startedAtNanos) / 1_000_000 }
    }

    override fun testPlanExecutionFinished(testPlan: TestPlan) {
        if (classTimings.isNotEmpty()) {
            writeCsv(
                "test-timings.csv",
                listOf("class", "duration_ms", "tests"),
                classTimings.entries
                    .sortedByDescending { it.value.durationMillis }
                    .map { (name, timing) -> listOf(name, timing.durationMillis.toString(), timing.tests.toString()) },
            )
        }
        if (testCaseTimings.isNotEmpty()) {
            writeCsv(
                "test-case-timings.csv",
                listOf("class", "test", "duration_ms"),
                synchronized(testCaseTimings) { testCaseTimings.sortedByDescending { it.durationMillis } }
                    .map { listOf(it.className, it.name, it.durationMillis.toString()) },
            )
        }
    }

    private fun recordTestCase(testIdentifier: TestIdentifier, finishedAtNanos: Long) {
        val startedAtNanos = testStartedAtNanos.remove(testIdentifier.uniqueId) ?: return
        val plan = testPlan ?: return

        // Walk up to the top-level class, collecting @Nested display names on the way.
        val path = mutableListOf(testIdentifier.displayName.removeSuffix("()"))
        var parent = plan.getParent(testIdentifier).orElse(null)
        while (parent != null) {
            val className = topLevelTestClassName(parent)
            if (className != null) {
                classTimings[className]?.let { it.tests++ }
                synchronized(testCaseTimings) {
                    testCaseTimings += TestCaseTiming(
                        className = className,
                        name = path.reversed().joinToString(" > "),
                        durationMillis = (finishedAtNanos - startedAtNanos) / 1_000_000,
                    )
                }
                return
            }
            path += parent.displayName
            parent = plan.getParent(parent).orElse(null)
        }
    }

    /** Only top-level classes count; `@Nested` classes and `@Suite` aggregators are skipped. */
    private fun topLevelTestClassName(testIdentifier: TestIdentifier): String? {
        val source = testIdentifier.source.orElse(null) as? ClassSource ?: return null
        val testClass = runCatching { source.javaClass }.getOrNull() ?: return null
        if (testClass.enclosingClass != null || testClass.isAnnotationPresent(Suite::class.java)) return null
        return testClass.name
    }

    /** Appends so several forks can share one file; the header is written only once. */
    private fun writeCsv(fileName: String, header: List<String>, rows: List<List<String>>) {
        val file = Path.of("target", "surefire-reports", fileName)
        Files.createDirectories(file.parent)
        val content = buildString {
            if (!Files.exists(file)) appendLine(header.joinToString(",") { csvField(it) })
            rows.forEach { row -> appendLine(row.joinToString(",") { csvField(it) }) }
        }
        Files.writeString(file, content, StandardOpenOption.CREATE, StandardOpenOption.APPEND)
    }

    private fun csvField(value: String) =
        if (value.any { it == ',' || it == '"' || it == '\n' }) "\"${value.replace("\"", "\"\"")}\"" else value
}
