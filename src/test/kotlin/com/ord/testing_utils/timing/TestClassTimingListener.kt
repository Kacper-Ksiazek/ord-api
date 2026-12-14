package com.ord.testing_utils.timing

import com.ord.core.ai_provider.timing.OpenAICallTiming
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
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Records wall-clock time per top-level test class (including class-level setup such as
 * Spring context and Testcontainers startup), per test, and per OpenAI call made during a test.
 * Surefire XML cannot attribute tests to a class in AllTestsSuite mode, hence this listener.
 *
 * Writes into `target/surefire-reports/`:
 * - `test-timings.csv` — per class,
 * - `test-case-timings.csv` — per test,
 * - `openai-call-timings.csv` — per OpenAI call (via [CollectingOpenAICallTimingRecorder]).
 *
 * CI turns them into a job summary. Registered via
 * `META-INF/services/org.junit.platform.launcher.TestExecutionListener`.
 */
class TestClassTimingListener : TestExecutionListener {

    private data class ClassTiming(val startedAtNanos: Long, var durationMillis: Long = 0, var tests: Int = 0)

    private data class RunningTest(val className: String, val name: String, val startedAtNanos: Long)

    private data class TestCaseTiming(val className: String, val name: String, val durationMillis: Long)

    private data class OpenAICall(val className: String?, val testName: String?, val timing: OpenAICallTiming)

    companion object {
        /** Tests running right now, by unique id. Test classes may run in parallel (junit-platform.properties). */
        private val runningTests = ConcurrentHashMap<String, RunningTest>()

        private val openAICalls = ConcurrentLinkedQueue<OpenAICall>()

        /**
         * Attributes an OpenAI call to the running test. The call arrives on a reactor thread, so it can only be
         * matched when exactly one test is running; with parallel test classes it is usually left unattributed
         * rather than guessed. Calls outside a test (class setup) have no test either.
         */
        fun recordOpenAICall(timing: OpenAICallTiming) {
            val test = runningTests.values.singleOrNull()
            openAICalls += OpenAICall(test?.className, test?.name, timing)
        }
    }

    private var testPlan: TestPlan? = null
    private val classTimings = ConcurrentHashMap<String, ClassTiming>()
    private val testCaseTimings = ConcurrentLinkedQueue<TestCaseTiming>()

    override fun testPlanExecutionStarted(testPlan: TestPlan) {
        this.testPlan = testPlan
    }

    override fun executionStarted(testIdentifier: TestIdentifier) {
        if (testIdentifier.isTest) {
            val runningTest = describeTest(testIdentifier) ?: return
            runningTests[testIdentifier.uniqueId] = runningTest
            return
        }
        val className = topLevelTestClassName(testIdentifier) ?: return
        classTimings.putIfAbsent(className, ClassTiming(System.nanoTime()))
    }

    override fun executionFinished(testIdentifier: TestIdentifier, testExecutionResult: TestExecutionResult) {
        val now = System.nanoTime()
        if (testIdentifier.isTest) {
            val runningTest = runningTests.remove(testIdentifier.uniqueId) ?: return
            classTimings[runningTest.className]?.let { it.tests++ }
            testCaseTimings += TestCaseTiming(
                className = runningTest.className,
                name = runningTest.name,
                durationMillis = (now - runningTest.startedAtNanos) / 1_000_000,
            )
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
                testCaseTimings
                    .sortedByDescending { it.durationMillis }
                    .map { listOf(it.className, it.name, it.durationMillis.toString()) },
            )
        }
        if (openAICalls.isNotEmpty()) {
            writeCsv(
                "openai-call-timings.csv",
                listOf(
                    "class", "test", "operation", "model", "streamed",
                    "ttft_ms", "total_ms", "input_tokens", "output_tokens",
                ),
                openAICalls.map { call ->
                    val timing = call.timing
                    listOf(
                        call.className.orEmpty(),
                        call.testName.orEmpty(),
                        timing.operation,
                        timing.model,
                        timing.streamed.toString(),
                        timing.timeToFirstTokenMillis?.toString().orEmpty(),
                        timing.totalMillis.toString(),
                        timing.inputTokens.toString(),
                        timing.outputTokens.toString(),
                    )
                },
            )
            openAICalls.clear()
        }
    }

    /** Resolves the top-level class and the `@Nested` path of a test, e.g. `Positive > 200 - ...`. */
    private fun describeTest(testIdentifier: TestIdentifier): RunningTest? {
        val plan = testPlan ?: return null
        val path = mutableListOf(testIdentifier.displayName.removeSuffix("()"))
        var parent = plan.getParent(testIdentifier).orElse(null)
        while (parent != null) {
            val className = topLevelTestClassName(parent)
            if (className != null) {
                return RunningTest(className, path.reversed().joinToString(" > "), System.nanoTime())
            }
            path += parent.displayName
            parent = plan.getParent(parent).orElse(null)
        }
        return null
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
