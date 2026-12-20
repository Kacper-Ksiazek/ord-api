package com.ord.architecture

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.util.concurrent.Future

@DisplayName("- Architecture: reactive chain")
class TestReactiveRules {

    @Test
    @DisplayName("Production code never blocks the reactive chain (outside bootstrap code)")
    fun neverBlockTheReactiveChain() {
        classes().that().resideInAPackage("${ArchitectureClasses.ROOT_PACKAGE}..")
            .should(notBlock())
            .because(AiRule.NEVER_BLOCK_THE_REACTIVE_CHAIN.because)
            .check(ArchitectureClasses.main)
    }

    private fun notBlock() = object : ArchCondition<JavaClass>("not call a blocking Reactor or Future method") {
        override fun check(javaClass: JavaClass, events: ConditionEvents) {
            if (javaClass.topLevel.name in BOOTSTRAP_CLASSES) return

            javaClass.methodCallsFromSelf
                .filter { call -> isBlockingCall(call.targetOwner, call.name) }
                .forEach { call -> events.add(SimpleConditionEvent.violated(call, call.description)) }
        }
    }

    private fun isBlockingCall(owner: JavaClass, methodName: String): Boolean = when {
        owner.isAssignableTo(Mono::class.java) -> methodName in BLOCKING_MONO_METHODS
        owner.isAssignableTo(Flux::class.java) -> methodName in BLOCKING_FLUX_METHODS
        owner.isAssignableTo(Future::class.java) -> methodName in BLOCKING_FUTURE_METHODS
        else -> false
    }

    companion object {
        /**
         * One-off startup code that may block, as the rule allows: the database check before the app
         * serves traffic, and the e2e-profile seeder that runs once at startup.
         */
        private val BOOTSTRAP_CLASSES = setOf(
            "com.ord.Application",
            "com.ord.ApplicationKt",
            "com.ord.e2e.E2eDataSeeder",
        )

        private val BLOCKING_MONO_METHODS = setOf("block", "blockOptional")
        private val BLOCKING_FLUX_METHODS = setOf("blockFirst", "blockLast", "toIterable", "toStream")
        private val BLOCKING_FUTURE_METHODS = setOf("get", "join")
    }
}
