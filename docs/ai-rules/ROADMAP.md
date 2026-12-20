# AI Rules — Roadmap & Knowledge Snapshot

Living document. It records the detected stack, the rule categories, the repo areas each
category covers, and progress. Subagents check off items as they finish writing rules.

## Detected stack

- **Language:** Kotlin 2.4.10 (JVM target 17, Java 24 toolchain)
- **Framework:** Spring Boot 4.1.1, **WebFlux (fully reactive)**, Jackson 3
- **Persistence:** Spring Data **R2DBC** + PostgreSQL; Flyway migrations; H2 (CI fallback)
- **Auth:** OTP (email) → opaque HttpOnly session cookie; reactive Spring Security
- **AI:** OpenAI integration — prompts (file-based templates), structured outputs, SSE
  streaming, per-operation GPT token-usage logging
- **API docs:** SpringDoc OpenAPI + Swagger UI; `openapi.json` exported; TS `types-package`
- **Testing:** JUnit 5 (Suite), Kotest assertions, Testcontainers (Postgres), WebTestClient,
  ArchUnit (architecture tests that enforce rules from this knowledge base)
- **Build/Run:** Maven (`mvnw`), Docker / docker-compose, Heroku deploy via GitHub Actions
- **App domain:** AI-powered language/vocabulary learning (words, banks, games, conversations)

## Architecture summary

Strict vertical slicing under `com.ord`: `config/`, `core/`, `features/`, `exceptions/`,
`shared/`. Every feature follows
`Controller → Facade(interface+impl) → Service(interface+impl) → Repository(+CustomMethods/impl)
→ Entity / Mapper / DTO`. All resources are user-scoped via `IdentifiableUserResource` +
`UserResourceRepository` + `UserResourceService`.

## Categories

| Category | Covers (repo areas) | Status |
|----------|---------------------|--------|
| `general` | Top-level layout, package/file naming, `core` vs `features` vs `shared`, Kotlin file conventions | [x] (6) |
| `architecture` | The Controller→Facade→Service→Repository→Entity/Mapper/DTO layering; feature directory layout; base abstractions (`UserResourceService`, `UserResourceRepository`, `IdentifiableUserResource`, mappers) | [x] (9) |
| `kotlin` | Data classes, null handling (`?:`, `error(...)`), default args, `companion object` constants, extension functions, enums | [x] (8) |
| `reactive` | WebFlux + Reactor `Mono`/`Flux` usage, composition (`flatMap`/`map`/`zip`/`collectList`), no blocking, SSE streaming | [x] (9) |
| `persistence` | R2DBC repositories, `*CustomMethods` + `R2dbcEntityTemplate` raw SQL, enum/`Json` binding, `OffsetDateTime`→`Instant`, `@Table` entities, Flyway migration naming/conventions | [x] (13) |
| `api-design` | Controllers, REST path/verb/status conventions, request/response DTOs, Jakarta validation + custom validators, OpenAPI/Swagger annotations, OpenAPI contract & TS types-package | [x] (10) |
| `security-auth` | OTP→opaque session-cookie flow, `@AuthenticatedUser` resolver, reactive Spring Security config, user-scoping of all data, anonymous vs authorized paths, CSRF Origin allowlist | [x] (10) |
| `ai-integration` | `OpenAIAPIClientService` request/streaming APIs, GPT token-usage logging per operation key, response parsing/validation callbacks, `BadGatewayException` handling for AI failures | [x] (8) |
| `prompts` | Prompt management: file-based `.md` templates under `resources/prompts/` (+ `guidelines.md`), `AvailablePrompts` enum registry, `Prompt`/`PromptCache` loading & `{{param}}` substitution, structured-output schemas (`StructuredOutputTemplate` + `structured_outputs/features/**`), wiring a prompt to its schema and operation key, streamed example lines (`» ` after a blank line) | [x] (10) |
| `error-handling` | `exceptions/REST/*` hierarchy, `RESTExceptionHandler` `@ControllerAdvice`, error response DTO, switchIfEmpty→NotFound pattern | [x] (7) |
| `testing` | Controller integration tests, `ControllerTestBase`, `*APIClient` wrappers, seeders/factories, Kotest matchers, Testcontainers, `AllTestsSuite` registration, AI smoke stubs, architecture tests enforcing these rules | [x] (14) |
| `git-workflow` | Commit policy (never self-commit; ask + push), migration immutability, OpenAPI re-export discipline | [x] (7) |

## Enforcement

Rules a machine can check are enforced by tests in `src/test/kotlin/com/ord/architecture/` (and the
runtime `com.ord.security.TestSecurityRouteAccess`). An enforced rule ends with an `## Enforced by`
section and is registered in the `AiRule` enum; `TestAiRulesSync` keeps both sides in sync. Existing
debt is listed as `KnownViolations` in each test and may only shrink. See
`testing/enforce-ai-rules-with-architecture-tests.md`. Rules without that section are checked in
review only.

## Concept docs (`docs/ai-rules/concept/`)

| Document | Purpose |
|----------|---------|
| `project-brief.md` | Product domain, consumers, what “consistency” means here |
| `agent-behavior.md` | How agents communicate, precedence when rules conflict, git approval |
| `review-context.md` | Idea gate on, plus the invariants automated idea and code review enforce |

## Progress

- [x] Repo analysis
- [x] Concept brief (`concept/project-brief.md`)
- [x] Agent behavior (`concept/agent-behavior.md`)
- [x] Roadmap
- [x] `general` rules
- [x] `architecture` rules
- [x] `kotlin` rules
- [x] `reactive` rules
- [x] `persistence` rules
- [x] `api-design` rules
- [x] `security-auth` rules
- [x] `ai-integration` rules
- [x] `prompts` rules
- [x] `error-handling` rules
- [x] `testing` rules
- [x] `git-workflow` rules
- [x] Pointer files (`.cursor/rules/ai-rules.mdc`, `CLAUDE.md`)
