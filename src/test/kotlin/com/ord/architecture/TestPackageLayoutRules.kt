package com.ord.architecture

import com.ord.architecture.KnownViolations.Companion.dependency
import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("- Architecture: package layout")
class TestPackageLayoutRules {

    private val classes = ArchitectureClasses.main

    @Test
    @DisplayName("Production code lives in the known top-level packages; only Application sits in the root")
    fun topLevelPackages() {
        classes().that().resideInAPackage("${ArchitectureClasses.ROOT_PACKAGE}..")
            .and().resideOutsideOfPackage(ArchitectureClasses.ROOT_PACKAGE)
            .should().resideInAnyPackage(*TOP_LEVEL_PACKAGES.map { "com.ord.$it.." }.toTypedArray())
            .because(AiRule.TOP_LEVEL_PACKAGE_LAYOUT.because)
            .check(classes)

        classes().that().resideInAPackage(ArchitectureClasses.ROOT_PACKAGE)
            .should().haveNameMatching("""com\.ord\.Application(Kt)?(\$.*)?""")
            .because(AiRule.TOP_LEVEL_PACKAGE_LAYOUT.because)
            .check(classes)
    }

    @Test
    @DisplayName("shared/ depends on neither core/ nor features/")
    fun sharedIsDomainAgnostic() {
        val known = KnownViolations(
            dependency("com.ord.shared.tts.AvailableTTSVoices", "com.ord.core.langugae_proficiency.model.enums.LanguageName"),
        )

        classes().that().resideInAPackage("com.ord.shared..")
            // Structured-output schemas derive their enum values from the domain enums on purpose:
            // see docs/ai-rules/prompts/derive-schema-enums-from-kotlin-enums.md.
            .and().resideOutsideOfPackage("com.ord.shared.prompts.structured_outputs..")
            .should(notDependOn(coreOrFeatures, known))
            .because(AiRule.CORE_VS_FEATURES_VS_SHARED.because)
            .check(classes)

        known.shouldHaveNoStaleEntries(AiRule.CORE_VS_FEATURES_VS_SHARED)
    }

    private val coreOrFeatures = DescribedPredicate.describe<JavaClass>("classes in core/ or features/") {
        it.packageName.startsWith("com.ord.core.") || it.packageName.startsWith("com.ord.features.")
    }

    companion object {
        private val TOP_LEVEL_PACKAGES = listOf("config", "core", "features", "exceptions", "shared", "stubs", "e2e")
    }
}
