# Top-level package layout

All production code lives under `src/main/kotlin/com/ord/`. The only file directly in that root package is `Application.kt`; everything else belongs to one of seven top-level packages: `config/`, `core/`, `features/`, `exceptions/`, `shared/`, plus `stubs/` (AI and TTS stubs for tests and e2e) and `e2e/` (e2e-profile seeding and guards). Do not invent new top-level packages.

## Good

```text
src/main/kotlin/com/ord/
├── Application.kt        # @SpringBootApplication entry point + main()
├── config/              # Spring config + @ConfigurationProperties
├── core/                # foundational domain concerns (auth, user, word, ...)
├── features/            # self-contained feature modules
├── exceptions/          # custom exceptions + handlers
├── shared/              # generic, domain-agnostic infrastructure
├── stubs/               # AI/TTS stubs used by smoke tests and the e2e profile
└── e2e/                 # e2e-profile user provisioning, seeding and whitelist guard
```

## Bad

```text
src/main/kotlin/com/ord/
├── Application.kt
├── controllers/         # no global "controllers" package — controllers live inside their feature/core module
├── utils/               # belongs under shared/utils
├── WordEntity.kt        # domain classes must live in core/ or features/, not the root package
└── services/            # no global "services" package
```

## Enforced by

`com.ord.architecture.TestPackageLayoutRules` (runs in `AllTestsSuite`). Checks the allowed top-level packages and that only `Application` sits in the root package.

Change this rule and its test in the same PR: `com.ord.architecture.TestAiRulesSync` fails when they drift apart.
