# core/ vs features/ vs shared/

Place a module by its role: `core/` holds foundational domain concerns the rest of the app depends on (`auth`, `user`, `word`, `langugae_proficiency`, `ai_provider_usage`, `security`, `ai_provider`); `features/` holds self-contained product features (`conversation`, `game`, `bank`, `ai_explainer`, ...); `shared/` holds generic, domain-agnostic infrastructure (base interfaces, mappers, utils, extensions, prompts) with no business logic. `shared/` must never depend on `core/` or `features/`. The one sanctioned exception is `shared/prompts/structured_outputs/`: schemas derive their enum values from the domain enums (see `prompts/derive-schema-enums-from-kotlin-enums.md`). `shared/tts/AvailableTTSVoices` keying voices by `LanguageName` is known debt, not a pattern to copy.

## Good

```kotlin
// Generic base type with no domain knowledge -> shared/
package com.ord.shared.models

interface IdentifiableUserResource {
    val id: UUID?
    val userId: UUID
}

// A concrete domain entity that uses it -> core/ (foundational) or features/
package com.ord.core.word.models.word

@Table("words")
data class WordEntity(
    @Id override val id: UUID? = null,
    override var userId: UUID,
    var sourceWord: String,
) : IdentifiableUserResource
```

## Bad

```kotlin
// WRONG: shared/ must stay domain-agnostic; it cannot import a feature type
package com.ord.shared.models

import com.ord.features.conversation.models.conversation.ConversationEntity // shared -> features dependency

class ConversationHelper { /* ... */ }
```

## Enforced by

`com.ord.architecture.TestPackageLayoutRules` (runs in `AllTestsSuite`). Checks that `shared/` depends on neither `core/` nor `features/`, except `shared/prompts/structured_outputs/` (see below). Code that broke the rule before it was enforced is listed as `KnownViolations` in that test. The list may only shrink: never add an entry to make new code pass.

Change this rule and its test in the same PR: `com.ord.architecture.TestAiRulesSync` fails when they drift apart.
