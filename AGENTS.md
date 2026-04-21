# AGENTS.md

## Start Here

- Read `README.md`, `CLAUDE.md`, and `docs/architecture/overview.md` before making non-trivial changes.
- Use the local Codex skills from `.codex/skills/` when they match the task:
  - `hexagonal-architecture` for backend code, module boundaries, migrations, wiring, ports/adapters, and integration tests.
  - `documentation` for anything under `docs/` or for writing plans/specs.
  - `git-commit` only when the user explicitly asks to commit or push.
- Treat `backend/**/build`, `backend/.gradle`, `backend/.kotlin`, `backend/buildSrc/build`, and `.idea` as generated or IDE state. Do not edit them unless the task is explicitly about build tooling or IDE configuration.

## Repository Overview

- `backend/` is a Kotlin modular monolith built with Ktor, Gradle Kotlin DSL, JOOQ, Flyway, and PostgreSQL.
- `docs/` holds architecture notes and feature plans.
- `docker-compose.yml` starts the local PostgreSQL used by the application.
- The template currently contains two bounded contexts:
  - `account` with `account-core`, `account-in`, `account-out`, `account-persistence`, `account-itest`
  - `product` with `product-core`, `product-in`, `product-persistence`, `product-itest`
- Shared building blocks live in `commons`; composition and transaction wiring live in `application`; convention plugins live in `buildSrc`.

## Working Directories And Commands

- Run Gradle from `backend/`.
- In PowerShell, prefer `.\gradlew.bat`; in POSIX shells, use `./gradlew`.

```powershell
cd backend
.\gradlew.bat build
.\gradlew.bat test
.\gradlew.bat :account:account-itest:test
.\gradlew.bat :product:product-itest:test
.\gradlew.bat :application:run
```

```powershell
docker-compose up -d postgres
```

- The application entry point is `backend/application/src/main/kotlin/com/example/template/application/Application.kt`.
- Runtime config lives in `backend/application/src/main/resources/application.yml`.

## Architecture Rules

- Follow strict hexagonal architecture. Dependency direction is adapters -> core -> commons, with `application` as the composition root.
- `*-core` may depend only on `commons`. No Ktor, JOOQ, HTTP clients, serialization libraries, or imports from other bounded contexts.
- `*-in`, `*-out`, and `*-persistence` are adapters. Keep them dumb: translation, serialization, transport, and persistence only. No business decisions in adapters.
- Cross-context calls must go through an outbound port declared in the caller's core and implemented in `application/wiring/gateway/`.
- One gateway method should delegate to one foreign UseCase call. Sequencing belongs in a core orchestrator service, not in the gateway.
- Transactions belong in `application/wiring/transactional/`. Transactional wrappers must contain zero business logic.
- Expected business failures return `Result<T>` and `DomainError`; do not throw for expected domain outcomes.
- All UseCase and non-repository port methods must be `suspend`.
- Use `launchInherited()` instead of raw `launch {}` or `async {}` when context propagation matters.
- Add new error codes to `backend/commons/src/main/kotlin/.../error/ErrorCodes.kt`.
- Domain validation belongs in value objects inside `*-core/domain/value/`, not in HTTP routes or persistence adapters.
- Domain model fields should be value objects, not raw `String` or `Int`, except for unavoidable primitives such as timestamps.

## Module And Package Conventions

- Each bounded context uses this shape:
  - `*-core`: domain models, value objects, inbound/outbound ports, services
  - `*-in`: Ktor routes and transport DTOs
  - `*-out`: external transport adapters when needed
  - `*-persistence`: JOOQ repositories and Flyway migrations
  - `*-itest`: real integration tests
- `application/wiring/` contains `buildXxxModule()` composition functions.
- `application/wiring/gateway/` contains cross-context gateway adapters.
- `application/wiring/transactional/` contains transaction-boundary wrappers.
- The `in` package uses Kotlin backticks: `` `in` ``.

## Testing Workflow

- Use test-driven development for behavior changes: write the failing test before implementation.
- For new features and bug fixes, the primary test should live in the relevant `*-itest` module and drive the system through real HTTP.
- Do not mock or fake core interfaces in `*-itest`. Use the production wiring and Testcontainers PostgreSQL.
- Resource layout in `*-itest` should follow the existing pattern:
  - `application-itest.yml`
  - `requests/*.json`
  - `responses/*.json`
  - `db/init/*.sql`
  - `infra/itest-containers.properties`
- Test not only the happy path. Cover conflict paths, validation failures, not-found cases, and rollback-sensitive flows.

## Database And Persistence Rules

- Flyway migrations live under `<bc>/<bc>-persistence/src/main/resources/db/migration/<bc>/`.
- Migration filenames must be `V<YYYYMMDDHHMMM>__<bc>_<description>.sql`.
- Migration versions must be globally unique across all bounded contexts because Flyway history is shared.
- Never edit an applied migration. Add a new migration instead.
- Every new query in `*-persistence` must have the supporting indexes. Add a migration if the index does not already exist.
- Keep raw table and field names centralized in `JooqTables.kt`.
- For multi-table JOOQ queries, use aliases and fully qualified column references.

## Dependencies And Build Logic

- Do not add external library coordinates directly to module `build.gradle.kts` files.
- External dependencies are managed through convention plugins in `backend/buildSrc/src/main/kotlin/`:
  - `core-conventions`
  - `ktor-conventions`
  - `client-conventions`
  - `db-conventions`
  - `itest-conventions`
  - `ktlint-conventions`
- Module build files should mostly declare `project(...)` dependencies.
- Current baseline versions are centralized in `backend/gradle/dependencies.versions.properties` and include Kotlin `2.3.10`, Ktor `3.4.0`, JOOQ `3.20.11`, and PostgreSQL driver `42.7.9`.

## Documentation Workflow

- Documentation is written in English and uses ISO dates (`YYYY-MM-DD`).
- Keep active plans in `docs/features/`. When a feature is completed, move the plan to `docs/archive/completed-features/`.
- New docs should use YAML frontmatter. Follow `docs/features/TEMPLATE.md` for feature plans.
- When architecture, public endpoints, module layout, or workflows change, update the relevant documentation in `docs/architecture/overview.md` and `README.md`.

## Style And Formatting

- Respect `backend/.editorconfig`: UTF-8, LF line endings, 4-space indentation, final newline, trimmed trailing whitespace.
- Kotlin style uses `ktlint_code_style = intellij_idea`, `max_line_length = 160`, and forbids wildcard imports.
- Preserve the existing naming conventions from the README glossary: `*UseCase`, `*Command`, `*View`, `*Repository`, `*Port`, `*Gateway`, `Transactional*UseCase`, `Jooq*Repository`, `*ITest`.
