# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## MANDATORY: Load Skills at Session Start

**At the beginning of every session, before writing any code**, load the development skill file into context:

- `.claude/skills/hexagonal-architecture/SKILL.md` — module structure, dependency rules, adapter purity, port contracts,
  transaction boundaries

**Follow these rules at all times. Do NOT write code that violates skill rules. Run the validation checklist from the
skill BEFORE and AFTER writing code.**

## MANDATORY: Test-Driven Development

**Write tests BEFORE implementation, not after.** For every new feature or bug fix:

1. **Write the failing test first** — place in `*-itest` with real infrastructure (Testcontainers), no mocks of core
   interfaces
2. **Test via HTTP** — tests drive real transport end-to-end, not direct service calls
3. **Run it — confirm it fails** for the right reason
4. **Write the minimum code** to make it pass
5. **Refactor** if needed, tests stay green

Tests must cover **all code paths**, not just the happy first-insert path. For upsert/conflict logic — test the conflict
path. For error handling — test the error path.

## Project Overview

A presentation-grade template for a Kotlin modular monolith built with Kotlin + Ktor, following strict hexagonal (ports
& adapters) architecture per bounded context. Use as a starting point for new projects.

## Build & Run Commands

```bash
# All commands run from backend/
cd backend

# Build
./gradlew build                                    # Full build
./gradlew :account:account-core:build              # Single module

# Tests
./gradlew test                                     # All tests
./gradlew :account:account-itest:test              # Single itest module (requires Docker)

# Run locally (requires PostgreSQL — use docker-compose up -d postgres)
./gradlew :application:run
```

## Architecture (MUST READ: .claude/skills/hexagonal-architecture/SKILL.md)

Each bounded context has 4 modules:

| Module          | Role                                                                | Depends on                       |
|-----------------|---------------------------------------------------------------------|----------------------------------|
| `*-core`        | Domain models, use-cases (interfaces), ports (interfaces), services | Only `commons`                   |
| `*-in`          | HTTP route handlers                                                 | `*-core`                         |
| `*-persistence` | JOOQ repositories, Flyway migrations                                | `*-core`                         |
| `*-itest`       | Integration tests (real infra, no mocks)                            | All of the above + `application` |

### Hard Rules

- **Core is framework-free**: no Ktor, JOOQ, HTTP clients in `*-core`
- **Dependency direction**: adapters → core → commons. Never sideways (adapter-to-adapter, cross-entity adapter deps)
- **Cross-entity communication**: only through core ports/UseCases, wired in `application`
- **No external deps in build.gradle.kts**: all library coordinates come from convention plugins in `buildSrc/`
- **All port methods must be `suspend`**
- **Use `launchInherited()`** instead of raw `launch{}`/`async{}` to preserve trace context
- **Domain errors**: return `Result<T>` (Ok/Err), never throw for expected failures
- **Error codes**: add to `commons/src/main/kotlin/.../error/ErrorCodes.kt` (centralized)
- **Validation**: happens in `*-core` value objects, not in adapters
- **Transactions**: owned by `application` module, never by `*-core`
- **TX wrappers are logic-free**: no conditionals, error policies, or side effects in `Transactional*UseCase`

### Application Package Structure

- **`application/wiring/`** — `buildXxxModule()` functions that instantiate and wire services/adapters, returning data
  classes exposing only use-case interfaces
- **`application/wiring/gateway/`** — cross-context port implementations (`*Gateway` implementing `*Port`): type
  conversion + delegation to foreign BC UseCases. One port method = one UseCase call.
- **`application/wiring/transactional/`** — `Transactional*UseCase` TX boundary wrappers (zero business logic)

Entry point: `Application.kt`.

## Database Migrations

- Location: `<entity>/<entity>-persistence/src/main/resources/db/migration/<entity>/`
- Format: `V<YYYYMMDDHHMMM>__<entity>_<description>.sql`
- Versions must be globally unique across all contexts (Flyway has shared history)
- Never edit applied migrations — append new ones
- **Index discipline**: every new query in `*-persistence` must have matching indexes. When writing a new query — verify
  indexes exist, add migration if missing.

## Integration Tests

- Must go through real transport (HTTP requests), not direct service calls
- No mocks/stubs/fakes of `*-core` interfaces in `*-itest`
- Use Testcontainers for PostgreSQL
- Resource layout: `application-itest.yml`, `requests/*.json`, `responses/*.json`, `db/init/*.sql`,
  `infra/itest-containers.properties`
- **Write tests BEFORE implementation** — tests define the HTTP contract (endpoints, payloads, status codes).

## Dependencies & Versions

Centralized in `backend/gradle/dependencies.versions.properties`. Key versions: Kotlin 2.3.10, Ktor 3.4.0, JOOQ 3.20.11,
PostgreSQL driver 42.7.9.

Convention plugins in `backend/buildSrc/src/main/kotlin/`: `core-conventions`, `ktor-conventions`, `db-conventions`,
`itest-conventions`, `ktlint-conventions`.

## Package Structure

```
com.example.template.<entity>.core.
  domain.model/    # Entities, aggregates (*Models.kt files)
  domain.value/    # Value objects, constrained primitives (*Values.kt files)
  port.inbound/    # *UseCase interfaces
  port.outbound/   # *Repository, *Port interfaces
  service/         # UseCase implementations
```

Note: `*-in` package uses backticks (`` `in` ``) since `in` is a Kotlin reserved word.

## JOOQ Convention

For multi-table queries: always use table aliases and fully-qualified column references. No `select *`, no ambiguous
columns.
