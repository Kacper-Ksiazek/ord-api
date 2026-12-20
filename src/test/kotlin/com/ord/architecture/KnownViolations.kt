package com.ord.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty

/**
 * Violations that existed when a rule started being enforced, keyed by top-level class names.
 *
 * The list may only shrink: a new violation fails the rule, and so does an entry that no longer
 * matches anything (fixed debt must be removed from the list in the same change). Never add an
 * entry to make new code pass; fix the code or change the rule in `docs/ai-rules/` instead.
 */
class KnownViolations(private val entries: Set<String>) {
    private val used = mutableSetOf<String>()

    constructor(vararg entries: String) : this(entries.toSet())

    fun isKnown(entry: String): Boolean = (entry in entries).also { if (it) used += entry }

    fun shouldHaveNoStaleEntries(rule: AiRule) {
        withClue("Known violations that are fixed now: remove them from the list (${rule.because})") {
            (entries - used).sorted().shouldBeEmpty()
        }
    }

    companion object {
        fun dependency(origin: String, target: String) = "$origin -> $target"
    }
}

/**
 * Fails for every dependency on a [target] class, unless `origin -> target` (top-level class names)
 * is in [known].
 */
fun notDependOn(target: DescribedPredicate<JavaClass>, known: KnownViolations) =
    object : ArchCondition<JavaClass>("not depend on ${target.description}") {
        override fun check(javaClass: JavaClass, events: ConditionEvents) {
            javaClass.directDependenciesFromSelf
                .filter { target.test(it.targetClass) }
                .filterNot { known.isKnown(KnownViolations.dependency(javaClass.topLevel.name, it.targetClass.topLevel.name)) }
                .forEach { events.add(SimpleConditionEvent.violated(it, it.description)) }
        }
    }
