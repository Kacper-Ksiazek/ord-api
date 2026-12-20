# Register new test classes into the suite chain

CI runs `make test` on every pull request to `main` (`.github/workflows/smoke-tests.yml`) and before deploy on `main` (`.github/workflows/deploy.yml`). The suite entry point is `com.ord.AllTestsSuite` via `scripts/run-tests.sh`. `AllTestsSuite` selects test classes directly, so they all run in one launch and can run in parallel: it uses `@SelectPackages` for `com.ord.architecture`, `com.ord.controllers` and `com.ord.e2e` (any test class in those packages or their subpackages is picked up automatically), and `@SelectClasses` for single tests elsewhere. A test outside those packages must be added to `AllTestsSuite`'s `@SelectClasses`. A test that is not selected silently never runs in CI.

Do not select another `@Suite` class from `AllTestsSuite`: each nested suite runs as its own launch, one after another, so its classes cannot run in parallel with the rest. Feature suites such as `AllConversationControllersTestsSuite` are only for running one area locally.

## Good

```kotlin
// Packages are scanned; new controller and e2e tests need no registration.
@Suite
@SelectPackages(
    "com.ord.architecture",
    "com.ord.controllers",
    "com.ord.e2e",
)
@SelectClasses(
    value = [
        RecencyBucketCalculatorTest::class,
        ConversationActivityCalculatorTest::class,
    ]
)
class AllTestsSuite
```

## Bad

```kotlin
// New unit test outside the scanned packages that AllTestsSuite never selects.
package com.ord.features.billing
class BillingCalculatorTest { /* green locally */ }
// It never executes under `mvn -Dtest=com.ord.AllTestsSuite` in CI.

// Nesting a suite: its classes run in a separate, later launch instead of in parallel.
@SelectClasses(value = [AllControllersTestsSuite::class])
class AllTestsSuite
```

## Enforced by

`com.ord.architecture.TestTestingRules` (runs in `AllTestsSuite`). Checks that every concrete test class is selected by `AllTestsSuite`, by package or by class. Code that broke the rule before it was enforced is listed as `KnownViolations` in that test. The list may only shrink: never add an entry to make new code pass.

Change this rule and its test in the same PR: `com.ord.architecture.TestAiRulesSync` fails when they drift apart.
