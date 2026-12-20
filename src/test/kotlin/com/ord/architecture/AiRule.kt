package com.ord.architecture

import com.ord.security.TestSecurityRouteAccess
import kotlin.reflect.KClass

/**
 * The `docs/ai-rules/` files that are enforced by tests, each with the test classes that enforce it.
 *
 * [TestAiRulesSync] keeps this registry and the docs in sync: every listed file must exist and name
 * its enforcing tests in an `## Enforced by` section, and every doc with such a section must be listed
 * here. Pass [because] to an ArchUnit rule so a failure points at the rule file to read.
 */
enum class AiRule(
    val path: String,
    vararg enforcedBy: KClass<*>,
) {
    LAYERED_SLICE_CHAIN("architecture/layered-slice-chain.md", TestLayeringRules::class),
    CONTROLLERS_ONLY_DELEGATE("architecture/controllers-only-delegate.md", TestLayeringRules::class),
    FACADES_BUILD_RESPONSE_ENTITY("architecture/facades-orchestrate-and-build-responseentity.md", TestLayeringRules::class),
    SERVICES_HOLD_BUSINESS_LOGIC("architecture/services-hold-business-logic.md", TestLayeringRules::class),
    INTERFACE_PLUS_IMPL_SUBPACKAGE("architecture/interface-plus-impl-subpackage.md", TestConventionRules::class),
    MAPPERS_ARE_COMPONENTS("architecture/mappers-are-components-implementing-entity-mapper.md", TestConventionRules::class),
    ENTITIES_IMPLEMENT_IDENTIFIABLE_USER_RESOURCE(
        "architecture/entities-implement-identifiable-user-resource.md",
        TestConventionRules::class,
    ),
    TOP_LEVEL_PACKAGE_LAYOUT("general/top-level-package-layout.md", TestPackageLayoutRules::class),
    CORE_VS_FEATURES_VS_SHARED("general/core-vs-features-vs-shared.md", TestPackageLayoutRules::class),
    CONSTRUCTOR_INJECTION("kotlin/constructor-injection-private-val.md", TestConventionRules::class),
    NEVER_BLOCK_THE_REACTIVE_CHAIN("reactive/never-block-the-reactive-chain.md", TestReactiveRules::class),
    ROUTE_AI_CALLS_THROUGH_CLIENT(
        "ai-integration/route-ai-calls-through-openaiapiclientservice.md",
        TestConventionRules::class,
    ),
    DOCUMENT_ENDPOINTS("api-design/document-endpoints-with-operation-and-apiresponses.md", TestApiContractRules::class),
    HIDE_INJECTED_PARAMS("api-design/hide-injected-params-from-swagger.md", TestApiContractRules::class),
    REGISTER_SECURITY_PATHS(
        "security-auth/register-new-paths-in-security-configuration.md",
        TestSecurityRouteRules::class,
        TestSecurityRouteAccess::class,
    ),
    INJECT_AUTHENTICATED_USER(
        "security-auth/inject-authenticated-user-on-protected-endpoints.md",
        TestSecurityRouteRules::class,
    ),
    EXTEND_CONTROLLER_TEST_BASE("testing/extend-controllertestbase-for-controller-tests.md", TestTestingRules::class),
    REGISTER_TESTS_INTO_SUITES("testing/register-tests-into-suites.md", TestTestingRules::class),
    ENFORCE_AI_RULES_WITH_TESTS("testing/enforce-ai-rules-with-architecture-tests.md", TestAiRulesSync::class),
    ;

    val enforcedBy: List<KClass<*>> = enforcedBy.toList()

    val because: String get() = "see docs/ai-rules/$path"
}
