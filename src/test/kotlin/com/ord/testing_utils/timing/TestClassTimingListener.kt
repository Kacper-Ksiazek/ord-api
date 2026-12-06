package com.ord.testing_utils.timing

import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.support.descriptor.ClassSource
import org.junit.platform.engine.support.descriptor.MethodSource
import org.junit.platform.launcher.TestExecutionListener
import org.junit.platform.launcher.TestIdentifier
import org.junit.platform.launcher.TestPlan
import org.junit.platform.suite.api.Suite
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap

/**
 * Records wall-clock time per top-level test class, including class-level setup such as
 * Spring context and Testcontainers startup, which surefire XML reports do not capture.
 *
 * Writes `target/surefire-reports/test-timings.csv`; CI turns it into a job summary.
 * Registered via `META-INF/services/org.junit.platform.launcher.TestExecutionListener`.
 */
class TestClassTimingListener : TestExecutionListener {

    private data class ClassTiming(val startedAtNanos: Long, var durationMillis: Long = 0, var tests: Int = 0)

    private val timings = ConcurrentHashMap<String, ClassTiming>()

    override fun executionStarted(testIdentifier: TestIdentifier) {
        val className = topLevelTestClassName(testIdentifier) ?: return
        timings.putIfAbsent(className, ClassTiming(System.nanoTime()))
    }

    override fun executionFinished(testIdentifier: TestIdentifier, testExecutionResult: TestExecutionResult) {
        if (testIdentifier.isTest) {
            val source = testIdentifier.source.orElse(null) as? MethodSource ?: return
            timings[outerClassName(source.className)]?.let { it.tests++ }
            return
        }
        val className = topLevelTestClassName(testIdentifier) ?: return
        timings[className]?.let { it.durationMillis = (System.nanoTime() - it.startedAtNanos) / 1_000_000 }
    }

    override fun testPlanExecutionFinished(testPlan: TestPlan) {
        if (timings.isEmpty()) return
        val file = Path.of("target", "surefire-reports", "test-timings.csv")
        Files.createDirectories(file.parent)
        val header = if (Files.exists(file)) "" else "class,duration_ms,tests\n"
        val rows = timings.entries
            .sortedByDescending { it.value.durationMillis }
            .joinToString("") { (name, timing) -> "$name,${timing.durationMillis},${timing.tests}\n" }
        Files.writeString(file, header + rows, StandardOpenOption.CREATE, StandardOpenOption.APPEND)
    }

    /** Only top-level classes count; `@Nested` classes and `@Suite` aggregators are skipped. */
    private fun topLevelTestClassName(testIdentifier: TestIdentifier): String? {
        val source = testIdentifier.source.orElse(null) as? ClassSource ?: return null
        val testClass = runCatching { source.javaClass }.getOrNull() ?: return null
        if (testClass.enclosingClass != null || testClass.isAnnotationPresent(Suite::class.java)) return null
        return testClass.name
    }

    private fun outerClassName(className: String) = className.substringBefore('$')
}
