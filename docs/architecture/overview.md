---
title: Architecture Overview
status: stable
owner: platform
last_updated: 2026-04-21
---

# Architecture Overview

A minimal Kotlin modular monolith built with Ktor, following strict hexagonal (ports & adapters) architecture per
bounded context. Two bounded contexts (`account`, `product`) showcase every pattern used in production.

## Modules

```
backend/
├── buildSrc/                      # Gradle convention plugins (library coordinates live here)
├── commons/                       # Result<T>, DomainError, ErrorCodes, Clock, DbContext, launchInherited
├── account/
│   ├── account-core/              # Domain models, value objects, UseCase + Port interfaces, services
│   ├── account-in/                # HTTP routes + JSON request/response models
│   ├── account-persistence/       # JOOQ repositories, Flyway migrations
│   └── account-itest/             # Integration tests (real HTTP + Testcontainers Postgres)
├── product/                       # Same 4-module shape; depends on account via a cross-BC port
│   └── ...
└── application/                   # Composition root: Application.kt, wiring, gateways, TX wrappers
```

Each bounded context has 4 modules (`core`, `in`, `persistence`, `itest`). An optional `*-out` module is added when the
context needs outbound adapters like Redis or HTTP clients.

## Dependency direction

```
adapters (-in, -persistence, -out) ──► *-core ──► commons
                                         ▲
                                         │
                                   application
                                 (composition root,
                                  wires everything)
```

- Core depends only on `commons`. Never on adapters, frameworks, or other entities.
- Adapters depend on core.
- `application` depends on all cores and adapters; wires them together.
- No sideways dependencies (adapter → adapter, core A → core B).

## Cross-BC communication

`product-core` cannot import `account-core`. When `CreateProductService` needs to verify an account exists, it declares
an outbound port in its own package:

```kotlin
// product-core/port/outbound/AccountLookupPort.kt
interface AccountLookupPort {
    suspend fun exists(accountId: AccountId): Boolean
}
```

`application/wiring/gateway/ProductAccountGateway.kt` implements that port by delegating to `account-core`'s
`GetAccountUseCase`. The gateway does type conversion only — no business logic.

One port method = one UseCase call. If more than one foreign UseCase needs to be called, introduce a second port method
and put the sequencing in a core orchestrator.

## Transaction boundaries

Transactions are owned by `application`, never by `*-core`. The pattern:

1. Core service (`CreateAccountService`) takes a `AccountRepository` dependency — no knowledge of DB connections.
2. `application/wiring/transactional/TransactionalCreateAccountUseCase` opens a transaction via `TransactionRunner`,
   instantiates the service with repositories bound to the transactional `DSLContext`, delegates once, and returns.
3. The TX wrapper contains **zero business logic** — no conditionals, no error policies, no side effects.

When a UseCase needs a TX action + a non-transactional cross-BC side effect (e.g., publish an event after commit), a
core orchestrator service aggregates the TX-wrapped port and an outbound port.

## Error handling

- Expected failures return `Result.Err(DomainError)` — `ValidationError`, `NotFoundError`, `ConflictError`,
  `ForbiddenError`, `InternalError`.
- Unexpected failures (DB down, network) throw; `RequestErrorHandling` in `application` maps them to 500.
- Error codes live in `commons/error/ErrorCodes.kt`, namespaced per BC (`ACCOUNT_NOT_FOUND`, `PRODUCT_NOT_FOUND`).
- HTTP adapters (`-in`) map domain error categories to HTTP status codes in a `respondError` helper.

## Database & migrations

- Each BC owns its Flyway migrations: `<entity>/<entity>-persistence/src/main/resources/db/migration/<entity>/`.
- Format: `V<YYYYMMDDHHMMM>__<entity>_<description>.sql`. Versions are globally unique (shared history).
- `application/db/Database.kt` runs Flyway at startup, pointing to all BC migration directories.
- JOOQ uses fully-qualified column references via `*Tables.kt` constants.

## Integration tests

- Each BC has a `*-itest` module that exercises the real HTTP stack end-to-end.
- Testcontainers brings up a real PostgreSQL; each scenario gets a fresh database.
- No mocks/stubs of core interfaces. The test drives the production wiring through `application.module()`.
- Payloads live in `src/test/resources/requests/*.json`; response templates in `responses/*.json` with wildcards
  (`{{ANY_STRING}}`) for unstable fields.

## Conventions

- **Value objects everywhere.** Domain model fields must be value objects (`AccountId`, `AccountDisplayName`), never
  raw `String`/`Int`. `Instant` is the only primitive allowed for timestamps.
- **`suspend` all the way.** Every port method is `suspend`. Use `launchInherited()` to preserve trace context.
- **Centralized versions.** Library coordinates live in `buildSrc` convention plugins; module `build.gradle.kts` files
  only declare `project(...)` dependencies.
