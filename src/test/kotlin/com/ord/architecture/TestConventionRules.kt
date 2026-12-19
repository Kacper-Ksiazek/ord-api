package com.ord.architecture

import com.ord.config.properties.OpenAIProperties
import com.ord.core.ai_provider.dto.OpenAIRequest
import com.ord.core.ai_provider.dto.factories.OpenAIRequestFactory
import com.ord.core.ai_provider.services.impl.OpenAIAPIClientServiceImpl
import com.ord.shared.models.IdentifiableUserResource
import com.ord.shared.models.mappers.UnidirectionalEntityMapper
import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.relational.core.mapping.Table
import org.springframework.stereotype.Component

@DisplayName("- Architecture: conventions")
class TestConventionRules {

    private val classes = ArchitectureClasses.main

    @Test
    @DisplayName("*Impl classes live in an impl/ subpackage and implement the interface they are named after")
    fun interfacePlusImplSubpackage() {
        val known = KnownViolations(
            // Lives in core/auth/api/facade/ next to its interface.
            "com.ord.core.auth.api.facade.AuthFacadeImpl",
        )

        classes().that().resideInAPackage("${ArchitectureClasses.ROOT_PACKAGE}..")
            .and().areTopLevelClasses()
            .and().haveSimpleNameEndingWith("Impl")
            .should(resideInAnImplSubpackage(known))
            .andShould(implementTheInterfaceTheyAreNamedAfter())
            .because(AiRule.INTERFACE_PLUS_IMPL_SUBPACKAGE.because)
            .check(classes)

        known.shouldHaveNoStaleEntries(AiRule.INTERFACE_PLUS_IMPL_SUBPACKAGE)
    }

    @Test
    @DisplayName("Entity mappers are @Components implementing the entity-mapper interfaces")
    fun mappersAreComponents() {
        val known = KnownViolations(
            // Maps OngoingGameEntity with extra JSON handling; does not implement the mapper interface.
            "com.ord.features.game.model.ongoing_game.OngoingGameMapper",
        )

        classes().that().resideInAnyPackage("com.ord..model..", "com.ord..models..")
            .and().areTopLevelClasses()
            .and().areNotInterfaces()
            .and().haveSimpleNameEndingWith("Mapper")
            .should().beMetaAnnotatedWith(Component::class.java)
            .andShould(beAnEntityMapper(known))
            .because(AiRule.MAPPERS_ARE_COMPONENTS.because)
            .check(classes)

        known.shouldHaveNoStaleEntries(AiRule.MAPPERS_ARE_COMPONENTS)
    }

    @Test
    @DisplayName("@Table entities that carry a userId implement IdentifiableUserResource")
    fun userOwnedEntitiesAreIdentifiable() {
        classes().that().areAnnotatedWith(Table::class.java)
            .and(haveAUserIdField())
            .should().beAssignableTo(IdentifiableUserResource::class.java)
            .because(AiRule.ENTITIES_IMPLEMENT_IDENTIFIABLE_USER_RESOURCE.because)
            .check(classes)
    }

    @Test
    @DisplayName("Dependencies are constructor-injected, never @Autowired into fields or setters")
    fun constructorInjectionOnly() {
        // The abstract game bases inject into lateinit fields so the game variants do not have to
        // pass these dependencies through their constructors.
        val known = KnownViolations(
            "com.ord.features.game.variants.shared.ai.AIGameServiceBase",
            "com.ord.features.game.variants.shared.ai.AIGenerateGameServiceBase",
            "com.ord.features.game.variants.shared.api.GameFacadeBase",
        )

        classes().that().resideInAPackage("${ArchitectureClasses.ROOT_PACKAGE}..")
            .should(notUseAutowiredMembers(known))
            .because(AiRule.CONSTRUCTOR_INJECTION.because)
            .check(classes)

        known.shouldHaveNoStaleEntries(AiRule.CONSTRUCTOR_INJECTION)
    }

    @Test
    @DisplayName("Only the OpenAI client knows the OpenAI wire format, endpoint and credentials")
    fun aiCallsGoThroughTheClient() {
        noClasses().that().resideInAPackage("${ArchitectureClasses.ROOT_PACKAGE}..")
            .and().resideOutsideOfPackages(*OPENAI_CLIENT_PACKAGES)
            .should().dependOnClassesThat().belongToAnyOf(
                OpenAIRequest::class.java,
                OpenAIRequestFactory::class.java,
                OpenAIProperties::class.java,
                OpenAIAPIClientServiceImpl::class.java,
            )
            .because(AiRule.ROUTE_AI_CALLS_THROUGH_CLIENT.because)
            .check(classes)
    }

    private fun resideInAnImplSubpackage(known: KnownViolations) =
        object : ArchCondition<JavaClass>("reside in an impl/ subpackage") {
            override fun check(javaClass: JavaClass, events: ConditionEvents) {
                val inImpl = javaClass.packageName.split('.').contains("impl")
                if (!inImpl && !known.isKnown(javaClass.name)) {
                    events.add(SimpleConditionEvent.violated(javaClass, "${javaClass.name} is not in an impl/ subpackage"))
                }
            }
        }

    private fun beAnEntityMapper(known: KnownViolations) =
        object : ArchCondition<JavaClass>("implement UnidirectionalEntityMapper or BidirectionalEntityMapper") {
            override fun check(javaClass: JavaClass, events: ConditionEvents) {
                val isEntityMapper = javaClass.isAssignableTo(UnidirectionalEntityMapper::class.java)
                if (!isEntityMapper && !known.isKnown(javaClass.name)) {
                    events.add(
                        SimpleConditionEvent.violated(javaClass, "${javaClass.name} does not implement an entity-mapper interface")
                    )
                }
            }
        }

    private fun notUseAutowiredMembers(known: KnownViolations) =
        object : ArchCondition<JavaClass>("not use @Autowired fields or setters") {
            override fun check(javaClass: JavaClass, events: ConditionEvents) {
                val autowired = (javaClass.fields + javaClass.methods).filter { it.isAnnotatedWith(Autowired::class.java) }
                if (autowired.isNotEmpty() && !known.isKnown(javaClass.topLevel.name)) {
                    autowired.forEach { events.add(SimpleConditionEvent.violated(it, "${it.fullName} is @Autowired")) }
                }
            }
        }

    private fun implementTheInterfaceTheyAreNamedAfter() =
        object : ArchCondition<JavaClass>("implement the interface they are named after (FooImpl : Foo)") {
            override fun check(javaClass: JavaClass, events: ConditionEvents) {
                val expectedInterface = javaClass.simpleName.removeSuffix("Impl")
                val implementsIt = javaClass.allRawInterfaces.any { it.simpleName == expectedInterface }
                if (!implementsIt) {
                    events.add(
                        SimpleConditionEvent.violated(
                            javaClass,
                            "${javaClass.name} does not implement an interface named $expectedInterface",
                        )
                    )
                }
            }
        }

    private fun haveAUserIdField() = DescribedPredicate.describe<JavaClass>("have a userId field") { javaClass ->
        javaClass.fields.any { it.name == "userId" }
    }

    companion object {
        /** The client itself, its Spring wiring, and the test stub that replaces it. */
        private val OPENAI_CLIENT_PACKAGES = arrayOf(
            "com.ord.core.ai_provider..",
            "com.ord.config..",
            "com.ord.stubs..",
        )
    }
}
