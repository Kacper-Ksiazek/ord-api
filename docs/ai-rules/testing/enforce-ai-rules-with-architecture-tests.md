# Enforce AI rules with architecture tests

A rule that a machine can check should be checked by a test, not only by review. Architecture tests live in `src/test/kotlin/com/ord/architecture/` (ArchUnit over the compiled classes, plus reflection over controller routes) and run in `AllTestsSuite` through `@SelectPackages("com.ord.architecture")`. They need no database, so run them alone with `mvn -Dtest='Test*Rules,TestAiRulesSync' test`.

Each enforced rule is registered in the `AiRule` enum with the test classes that enforce it, and its `.md` file ends with an `## Enforced by` section naming those classes. `TestAiRulesSync` fails in both directions: a registered rule whose file or section is missing, and a rule file whose section is not registered. When you change an enforced rule, change its test in the same PR, and the other way round.

Code that broke a rule before the rule was enforced is listed in a `KnownViolations` list inside the test. The list may only shrink: a new violation fails the test, and so does an entry that no longer matches anything, so fixed debt must be removed in the same change. Never add an entry to make new code pass; fix the code, or change the rule if the rule is wrong.

## Good

```kotlin
// AiRule.kt: register the rule doc with its enforcing test.
CONTROLLERS_ONLY_DELEGATE("architecture/controllers-only-delegate.md", TestLayeringRules::class),

// TestLayeringRules.kt: point the failure message at the rule file.
classes().that(Layers.controllers)
    .should(notDependOn(Layers.services.or(Layers.repositories), known))
    .because(AiRule.CONTROLLERS_ONLY_DELEGATE.because)
    .check(ArchitectureClasses.main)
known.shouldHaveNoStaleEntries(AiRule.CONTROLLERS_ONLY_DELEGATE)
```

```markdown
<!-- architecture/controllers-only-delegate.md -->
## Enforced by

`com.ord.architecture.TestLayeringRules` (runs in `AllTestsSuite`). ...
```

## Bad

```kotlin
// Silencing a new violation by growing the known-debt list.
val known = KnownViolations(
    dependency("com.ord.features.bank.api.BankController", "com.ord.features.bank.service.BankService"),
    dependency("com.ord.features.flashcards.api.FlashcardsController", "com.ord.features.flashcards.services.FlashcardService"), // new code
)
```

```markdown
<!-- A rule that claims enforcement but is not in AiRule: TestAiRulesSync fails. -->
## Enforced by

`com.ord.architecture.TestSomethingRules`
```

## Enforced by

`com.ord.architecture.TestAiRulesSync` (runs in `AllTestsSuite`). Checks that `AiRule` and the `## Enforced by` sections of the rule files agree.

Change this rule and its test in the same PR: `com.ord.architecture.TestAiRulesSync` fails when they drift apart.
