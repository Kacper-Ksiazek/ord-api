# Extend ControllerTestBase for controller tests

Controller tests must extend `ControllerTestBase` and forward the shared dependencies (`webClient`, `sessionProperties`, repositories, `passwordEncoder`, `aiProviderUsageRepository`) through the constructor. `ControllerTestBase` extends `TestcontainersConfig`, which wires the Postgres Testcontainer, runs Flyway migrations, and configures R2DBC — so by extending it you get a real database plus `faker`, `mockAuthenticatedUser(...)`, and `assertAiProviderUsageLogCreated(...)` for free. Inject feature-specific repositories as extra `@Autowired` constructor params.

## Good

```kotlin
class TestConversationCRUDFacade @Autowired constructor(
    private val conversationRepository: ConversationRepository,
    webClient: WebTestClient,
    sessionProperties: SessionProperties,
    languageProficiencyRepository: LanguageProficiencyRepository,
    userRepository: UserRepository,
    otpCodeRepository: OtpCodeRepository,
    passwordEncoder: PasswordEncoder,
    aiProviderUsageRepository: AiProviderUsageRepository
) : ControllerTestBase(
    webClient = webClient,
    sessionProperties = sessionProperties,
    languageProficiencyRepository = languageProficiencyRepository,
    userRepository = userRepository,
    otpCodeRepository = otpCodeRepository,
    passwordEncoder = passwordEncoder,
    aiProviderUsageRepository = aiProviderUsageRepository
)
```

## Bad

```kotlin
// Re-implements auth, faker, and container setup instead of reusing the base.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TestConversationCRUDFacade {
    @Autowired lateinit var webClient: WebTestClient
    // no Testcontainers/Flyway wiring, no mockAuthenticatedUser,
    // no assertAiProviderUsageLogCreated -> auth and DB plumbing copy-pasted everywhere
}
```

## Enforced by

`com.ord.architecture.TestTestingRules` (runs in `AllTestsSuite`). Checks that every concrete test class under `com.ord.controllers` extends `ControllerTestBase`.

Change this rule and its test in the same PR: `com.ord.architecture.TestAiRulesSync` fails when they drift apart.
