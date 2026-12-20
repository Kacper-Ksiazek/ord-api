package com.ord.architecture

import com.ord.architecture.KnownViolations.Companion.dependency
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.http.ResponseEntity

@DisplayName("- Architecture: layered vertical slices")
class TestLayeringRules {

    private val classes = ArchitectureClasses.main

    @Test
    @DisplayName("Controllers depend on facades only, never on services, repositories, mappers or entities")
    fun controllersOnlyDelegate() {
        val known = KnownViolations(
            dependency("com.ord.features.bank.api.BankController", "com.ord.features.bank.service.BankService"),
            dependency("com.ord.features.game.api.controllers.GamesController", "com.ord.features.game.services.OngoingGameService"),
        )

        classes().that(Layers.controllers)
            .should(
                notDependOn(
                    Layers.services.or(Layers.repositories).or(Layers.mappers).or(Layers.entities),
                    known,
                )
            )
            .because(AiRule.CONTROLLERS_ONLY_DELEGATE.because)
            .check(classes)

        known.shouldHaveNoStaleEntries(AiRule.CONTROLLERS_ONLY_DELEGATE)
    }

    @Test
    @DisplayName("Facades reach repositories only through services")
    fun facadesDoNotSkipTheServiceLayer() {
        val known = KnownViolations(
            dependency("com.ord.core.user.api.facades.impl.UsersFacadeImpl", "com.ord.core.security.UserRepository"),
            dependency(
                "com.ord.core.word.api.details.facades.impl.WordDetailsFacadeImpl",
                "com.ord.core.word.repositories.WordDetailsRepository",
            ),
            dependency(
                "com.ord.core.word.api.details.facades.impl.WordDetailsFacadeImpl",
                "com.ord.core.word.repositories.WordRepository",
            ),
            dependency(
                "com.ord.features.conversation.api.facades.impl.OngoingConversationFacadeImpl",
                "com.ord.features.conversation.repositories.ConversationMessageRepository",
            ),
            dependency(
                "com.ord.features.game.variants.crossword.api.CrosswordGameFacade",
                "com.ord.core.security.UserRepository",
            ),
        )

        classes().that(Layers.facades)
            .should(notDependOn(Layers.repositories, known))
            .because(AiRule.LAYERED_SLICE_CHAIN.because)
            .check(classes)

        known.shouldHaveNoStaleEntries(AiRule.LAYERED_SLICE_CHAIN)
    }

    @Test
    @DisplayName("Services never call facades or controllers")
    fun servicesDoNotCallUpwards() {
        noClasses().that(Layers.services)
            .should().dependOnClassesThat(Layers.facades)
            .orShould().dependOnClassesThat(Layers.controllers)
            .because(AiRule.LAYERED_SLICE_CHAIN.because)
            .check(classes)
    }

    @Test
    @DisplayName("Repositories never call services, facades or controllers")
    fun repositoriesDoNotCallUpwards() {
        noClasses().that(Layers.repositories)
            .should().dependOnClassesThat(Layers.services)
            .orShould().dependOnClassesThat(Layers.facades)
            .orShould().dependOnClassesThat(Layers.controllers)
            .because(AiRule.LAYERED_SLICE_CHAIN.because)
            .check(classes)
    }

    @Test
    @DisplayName("Services, repositories and mappers never build a ResponseEntity")
    fun onlyFacadesBuildResponseEntity() {
        noClasses().that(Layers.services)
            .or(Layers.repositories)
            .or(Layers.mappers)
            .should().dependOnClassesThat().areAssignableTo(ResponseEntity::class.java)
            .because("${AiRule.FACADES_BUILD_RESPONSE_ENTITY.because} and ${AiRule.SERVICES_HOLD_BUSINESS_LOGIC.because}")
            .check(classes)
    }
}
