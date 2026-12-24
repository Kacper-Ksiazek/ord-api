# ORD API

**AI-powered language-learning backend — fully reactive Kotlin / Spring WebFlux.**

ORD is the backend for a vocabulary-learning app where users manage a personal word learning list, practice through AI-generated games and conversations, and get on-demand explanations — all scoped to their CEFR proficiency level. Built as a personal learning project, it follows production-grade patterns: strict layering, a first-class OpenAPI contract, and full controller integration test coverage.

![Kotlin](https://img.shields.io/badge/Kotlin-2.1.21-7F52FF?logo=kotlin&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.2.3-6DB33F?logo=springboot&logoColor=white)
![WebFlux](https://img.shields.io/badge/WebFlux-reactive-6DB33F)
![R2DBC](https://img.shields.io/badge/R2DBC-non--blocking-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![Flyway](https://img.shields.io/badge/Flyway-migrations-CC0200?logo=flyway&logoColor=white)
![OpenAI](https://img.shields.io/badge/OpenAI-integrated-412991?logo=openai&logoColor=white)
![Session](https://img.shields.io/badge/Auth-OTP_→_session_cookie-000000)
![OpenAPI](https://img.shields.io/badge/OpenAPI-contract-6BA539?logo=openapiinitiative&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-containerized-2496ED?logo=docker&logoColor=white)
![Testcontainers](https://img.shields.io/badge/Testcontainers-integration_tests-000000)

## Highlights

- **Fully non-blocking stack** — Spring WebFlux + R2DBC end-to-end; SSE streaming for AI responses
- **OTP → session cookie** — email one-time codes, opaque token delivered via HTTP-only cookie; reactive Spring Security
- **AI-native features** — OpenAI for generation, review, and structured outputs; ElevenLabs for TTS; per-operation GPT token-usage logging
- **Strict layered architecture** — `Controller → Facade → Service → Repository → Entity / Mapper / DTO` with vertical feature slicing
- **Contract-first API** — SpringDoc OpenAPI spec exported to `openapi.json`; TypeScript types auto-published on change
- **Integration-tested** — 15+ controller test suites via Kotest + Testcontainers (PostgreSQL)

## Features

| Domain | What it does |
|--------|-------------|
| **Conversations** | Scenario-based AI chat with customizable interlocutors, per-message analysis, and learning tips |
| **Games** | AI-generated practice: crossword, sentence writing, words typing — with AI review |
| **AI Explainer** | On-demand phrase explanations |
| **TTS** | Text-to-speech via ElevenLabs |
| **Words & details** | Authenticated learning-list vocabulary — CRUD, search/filter, bookmarking, overview stats, AI fill-gaps, generated manuals, and enriched word details |
| **Language proficiencies** | Per-user CEFR levels (A1–C2) gating generative features |
| **Banks & groups** | List banks and organize words into collections and bank groups |

## Architecture

Every feature follows the same vertical slice under `com.ord`. All user data is scoped via `IdentifiableUserResource` + `UserResourceRepository` + `UserResourceService`.

```
src/main/kotlin/com/ord/
├── config/          # Security, OpenAPI, properties
├── core/            # Auth, users, words, AI client, TTS, proficiencies
├── features/        # Banks, games, conversations, explainer, …
├── shared/          # Base abstractions, prompts, validators, DTOs
└── exceptions/      # REST exception hierarchy + @ControllerAdvice
```

```mermaid
flowchart LR
    Client["Client"]
    Security["Session cookie filter"]
    Controller["Controller"]
    Facade["Facade"]
    Service["Service"]
    Repo["R2DBC Repository"]
    DB[("PostgreSQL")]
    OpenAI["OpenAI API"]
    ElevenLabs["ElevenLabs TTS"]
    SMTP["SMTP / OTP"]

    Client --> Security --> Controller --> Facade --> Service
    Service --> Repo --> DB
    Service --> OpenAI
    Service --> ElevenLabs
    Service --> SMTP
```

**Prompt system** — file-based `.md` templates under `resources/prompts/`, registered via `AvailablePrompts`, with structured-output JSON schemas for reliable AI responses.

## Tech stack

| Layer | Choices |
|-------|---------|
| **Language / framework** | Kotlin, Spring Boot, WebFlux, Reactor (`Mono` / `Flux`) — exact versions in `pom.xml` |
| **Persistence** | Spring Data R2DBC, PostgreSQL 16, Flyway migrations |
| **Auth** | OTP (email) → opaque HttpOnly session cookie, reactive Spring Security |
| **AI** | OpenAI Responses API, structured outputs, SSE streaming, ElevenLabs TTS |
| **API docs** | SpringDoc OpenAPI + Swagger UI |
| **Testing** | JUnit 5 Suite, Kotest, Testcontainers, WebTestClient |
| **Build / deploy** | Maven, Docker multi-stage build, GitHub Actions → Heroku |

## Getting started

### Prerequisites

- **JDK 24** (or compatible with the Maven toolchain in `pom.xml`)
- **Docker** & Docker Compose

### Run locally

1. Create a `.env` file in the project root (used by `docker-compose.yaml`):

```bash
DOCKER_DB_NAME=ord
DOCKER_DB_USER=ord
DOCKER_DB_PASSWORD=ord
OPEN_AI_KEY=sk-...
ELEVENLABS_API_KEY=...
EMAIL_FROM=noreply@example.com
SMTP_HOST=smtp.example.com
SMTP_PORT=587
SMTP_USERNAME=...
SMTP_PASSWORD=...
OTP_WHITELISTED_EMAILS=you@example.com
OTP_CODE_FOR_WHITELISTED_EMAILS=123456
```

2. Start the stack:

**Fast local dev** (recommended — DB in Docker, app on host, tests ignored):

```bash
make run           # first start
make restart       # after code changes
```

**Full local stack** (native API + frontend — from ord-ops):

```bash
cd ../ord-ops && make dev-up      # DB (Docker) + native API + frontend
make api-restart                  # after backend code changes
cd ../ord-ops && make dev-down
```

`docker compose up` in this repo starts **Postgres only** for native dev (`make db-up` / `scripts/dev-db-up.sh`). The `app` service is for manual image testing, not the default dev path.

Check what's running locally:

```bash
make status   # docker, api, front, storybook
```

### Production E2E setup

E2E worker accounts exist in production after the first deploy that includes migration `V19__seed_e2e_worker_users.sql`. OTP login uses a shared secret — not a user password.

**One-time checklist:**

1. Deploy ord-api with migration V19 (creates `e2e-ci-w0@ord.test` … `e2e-ci-w3@ord.test`).
2. Set host env vars:
   - `OTP_WHITELISTED_EMAILS=e2e-ci-w0@ord.test,e2e-ci-w1@ord.test,e2e-ci-w2@ord.test,e2e-ci-w3@ord.test`
   - `OTP_CODE_FOR_WHITELISTED_EMAILS=<random 6-digit>` — generate once:
     ```bash
     python3 -c "import random; print(f'{random.randint(0, 999999):06d}')"
     ```
3. Add the same OTP secret to GitHub Actions as `E2E_OTP_CODE` (ord-frontend follow-up).
4. Verify login: request OTP for `e2e-ci-w0@ord.test`, enter the secret code.

Keep `E2E_SEEDER_ENABLED=false` on production — Flyway is sufficient. Enable only if you need boot-time repair.

### Verify local API

```bash
curl http://localhost:8080/api/v1/health-check
```

Explore the API — Swagger UI at `http://localhost:8080/swagger-ui.html` (basic auth; defaults `admin` / `admin`, override via `SWAGGER_USERNAME` / `SWAGGER_PASSWORD`).

### Run tests

```bash
make test        # full suite with AI stubs (no OPEN_AI_KEY)
make test-live   # full suite against real OpenAI (requires .env.test with OPEN_AI_KEY)
```

### Export OpenAPI spec

```bash
make openapi   # requires a running API; writes openapi.json
```

### Makefile targets

Run `make help` for the full list.

**🔍 Status**

| Target | Description |
|--------|-------------|
| `make status` | Show docker / api / front / storybook status |

**💻 Native API (DB in Docker, JVM on host)**

| Target | Description |
|--------|-------------|
| `make db-up` | Start Postgres only (Docker) |
| `make db-wipe` | Wipe DB volume and restart Postgres |
| `make run` | Start native API in dev mode (no tests, DB in Docker) |
| `make restart` | Restart native API after code changes (no tests) |
| `make stop` | Stop native API process |

**🧪 Tests**

| Target | Description |
|--------|-------------|
| `make test` | Run full suite with AI stubs (no external OpenAI calls) |
| `make test-live` | Run full suite against real OpenAI (requires `OPEN_AI_KEY` in `.env.test`) |

**📄 OpenAPI**

| Target | Description |
|--------|-------------|
| `make openapi` | Export OpenAPI spec from a running API |

Playwright stack: use **ord-ops** (`make playwright-up` / `make playwright-down`).

Override frontend path: `make status ORD_FRONTEND_DIR=/path/to/ord-frontend`.

## CI / CD

| Workflow | Trigger | What it does |
|----------|---------|-------------|
| **Smoke tests** | Pull request → `main` | Runs `make test` (required check — blocks merge on failure) |
| **Integration tests** | Push to `main`; manual (`workflow_dispatch`, branch default `main`) | Runs `make test-live` against real OpenAI (`OPEN_AI_KEY` secret) |
| **Build, Test & Deploy** | Push to `main` | Smoke tests, then builds Docker image and deploys to Heroku |
| **Publish API Types** | Push to `main` when `openapi.json` changes | Generates TypeScript types and publishes to GitHub Packages |
| **Publish GHCR image** | Push to `main` | Builds and pushes `ghcr.io/kacper-ksiazek/ord-api` (`latest` + `sha-<commit>`) for E2E CI |

### E2E stack (CI / local)

The `docker-compose.e2e.yml` file starts a self-contained backend for Playwright E2E tests — no local `.env` required. It uses a pre-built image from GHCR (or override with `ORD_API_IMAGE`).

**Runtime profile `e2e`** (`SPRING_PROFILES_ACTIVE=e2e`):

- OpenAI and ElevenLabs clients use **fixture-based stubs** — no outbound calls to external AI APIs.
- OTP whitelist for deterministic auth (see below).
- Health check reports integration mode and profile: `GET /api/v1/health-check` → `"ai": "STUB", "tts": "STUB", "profile": "e2e"`.

```bash
cd ../ord-ops && make playwright-up
curl http://localhost:8080/api/v1/health-check
# {"application":"UP","database":"UP","ai":"STUB","tts":"STUB","profile":"e2e"}
cd ../ord-ops && make playwright-down
```

| Variable | E2E value |
|----------|-----------|
| `SPRING_PROFILES_ACTIVE` | `e2e` |
| `OTP_WHITELISTED_EMAILS` | `e2e-ci-w0@ord.test` … `e2e-ci-w3@ord.test` |
| `OTP_CODE_FOR_WHITELISTED_EMAILS` | `123456` |

Worker accounts are created by **Flyway V19** (`V19__seed_e2e_worker_users.sql`) on first boot. Optional runtime repair: `E2E_SEEDER_ENABLED=true`.

Stub fixtures live in `src/main/resources/stubs/ai/openai/`. Registry and dynamic builders: `src/main/kotlin/com/ord/stubs/ai/`. See [`docs/ai-rules/testing/smoke-tests-with-ai-stubs.md`](docs/ai-rules/testing/smoke-tests-with-ai-stubs.md) and [`docs/e2e-runtime-profile.md`](docs/e2e-runtime-profile.md).

## Testing

- **Suite entry point:** `com.ord.AllTestsSuite`
- **Pattern:** controller integration tests with `ControllerTestBase`, typed `*APIClient` wrappers, seeders/factories
- **Database:** real PostgreSQL via Testcontainers with Flyway migrations applied at suite start
- **Policy:** every new endpoint ships with integration tests registered in the suite

## Note

This is a personal / hobby project — not a commercial product — but it is intentionally built to production standards: reactive throughout, migration-managed schema, centralized error handling, and a maintained API contract.
