# Register every new endpoint path in SecurityConfiguration

The reactive filter chain only authorizes paths it knows about. When you add a controller, register its base path in `AUTHORIZED_PATHS` (requires a valid session) or, for truly public endpoints, in `ANONYMOUS_PATHS` (guarded by `AnonymousOnlyAuthorizationManager`). A path listed in neither array is not matched by any rule, so decide ownership explicitly rather than leaving it unconfigured. Both arrays are `internal` so the security tests can read them; keep them that way.

## Good

```kotlin
private val AUTHORIZED_PATHS = arrayOf(
    "/api/v1/auth/logout",
    "/api/v1/users/**",
    "/api/v1/words/**",
    "/api/v1/games/**",
    "/api/v1/conversations/**",
    "/api/v1/language-proficiencies/**",
    "/api/v1/ai-explainer/**",
    "/api/v1/flashcards/**", // newly added feature path
)
```

## Bad

```kotlin
@RestController
@RequestMapping("/api/v1/flashcards") // never added to AUTHORIZED_PATHS / ANONYMOUS_PATHS
class FlashcardsController(/* ... */) {
    // Authorization for this path is undefined in SecurityConfiguration
}
```

## Enforced by

`com.ord.architecture.TestSecurityRouteRules` and `com.ord.security.TestSecurityRouteAccess` (runs in `AllTestsSuite`). The static test checks that every route matches exactly one of the two path lists, that no pattern is stale, and that the anonymous routes are exactly the OTP login and the health check. Making a route public means extending `EXPECTED_ANONYMOUS_ROUTES` on purpose. The runtime test calls every protected route without a session and with an unknown session cookie, and expects `401`.

Change this rule and its test in the same PR: `com.ord.architecture.TestAiRulesSync` fails when they drift apart.
