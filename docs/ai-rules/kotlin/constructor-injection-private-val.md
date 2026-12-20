# Inject dependencies via the primary constructor as `private val`

Wire Spring components (`@Service`, `@Component`, `@Configuration`) through their primary constructor, declaring each dependency as `private val`. Do not use field injection (`@Autowired` on properties) or `lateinit var`. This makes dependencies explicit, immutable, and easy to test.

## Good

```kotlin
@Service
class ConversationServiceImpl(
    private val conversationRepository: ConversationRepository
) : ConversationService {
    // ...
}

@Configuration
@EnableWebFluxSecurity
class SecurityConfiguration(
    private val authManager: SessionReactiveAuthenticationManager,
    private val contextRepository: SessionSecurityContextRepository,
    private val apiAuthenticationEntryPoint: ApiAuthenticationEntryPoint,
)
```

## Bad

```kotlin
@Service
class ConversationServiceImpl : ConversationService {
    // Field injection: mutable, nullable until Spring wires it, awkward to construct in tests
    @Autowired
    lateinit var conversationRepository: ConversationRepository
}
```

## Enforced by

`com.ord.architecture.TestConventionRules` (runs in `AllTestsSuite`). Checks that no field or setter is `@Autowired`. Code that broke the rule before it was enforced is listed as `KnownViolations` in that test. The list may only shrink: never add an entry to make new code pass.

Change this rule and its test in the same PR: `com.ord.architecture.TestAiRulesSync` fails when they drift apart.
