# hex-monolith-template

Minimal presentation-grade template for a Kotlin modular monolith built with Ktor, following strict hexagonal (ports &
adapters) architecture per bounded context. Use as a starting point for new projects.

## What's inside

- **Two bounded contexts** showcasing all patterns:
    - `account` — CRUD + cascade delete (TX) + post-commit notification (via `account-out` webhook adapter)
    - `product` — depends on `account` via an outbound `AccountLookupPort`, wired through a Gateway in `application`
- **Modules per BC**: `*-core` (domain, ports, services), `*-in` (HTTP routes), `*-out` (external-service adapters —
  used here for the HTTP webhook notifier; optional), `*-persistence` (JOOQ + Flyway), `*-itest` (Testcontainers)
- **`commons`** — `Result<T>`, `DomainError`, `ErrorCodes`, `Clock`, `DbContext`, `launchInherited`
- **`application`** — `Application.kt` entry point, `buildXxxModule()` wiring, `*Gateway` cross-BC adapters,
  `Transactional*UseCase` TX wrappers
- **`buildSrc`** — convention plugins (`core`, `ktor`, `client`, `db`, `itest`, `ktlint`)
- **`docs/`** — architecture overview, feature-plan template
- **`.claude/skills/hexagonal-architecture/SKILL.md`** — rules encoded as a Claude Code skill
- **`CLAUDE.md`** — session-load directives

## Build & run

```bash
cd backend

./gradlew build                                     # compile + tests
./gradlew :account:account-itest:test               # single itest module (requires Docker)
./gradlew :application:run                          # start server on :8080
```

A local PostgreSQL is required to run the app (not for compile). Bring one up with:

```bash
docker-compose up -d postgres
```

## Endpoints

```
GET    /health
POST   /accounts                        { "displayName": "..." }
GET    /accounts/{accountId}
GET    /accounts
DELETE /accounts/{accountId}            # cascade: deletes owned products (TX) + post-commit notification
POST   /products                        { "name": "...", "ownerAccountId": "..." }
GET    /products/{productId}
GET    /products
POST   /signup                          { "displayName": "...", "productName": "..." }   # cross-BC TX
```

## Naming glossary

Every suffix here is a load-bearing convention — it tells you which module the file lives in, what it may depend on,
and how it is tested.

### Domain layer (`*-core`)

The heart of each bounded context. Contains the domain model, business rules, and port interfaces — nothing else.
Depends only on `commons`: no Ktor, no JOOQ, no HTTP clients, no serialization frameworks. Everything here can be
unit-tested in pure JVM without Testcontainers. Input crosses in via `*UseCase` (inbound port), output crosses out via
`*Repository` / `*Port` (outbound port). Services contain the logic; adapters in sibling modules implement the ports.

| Suffix / pattern        | Where                       | Meaning                                                                                                                                                   |
|-------------------------|-----------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| `*Models.kt`            | `core/domain/model/`        | Aggregates and entities. Every field is a value object — never raw `String`/`Int`.                                                                        |
| `*Values.kt`            | `core/domain/value/`        | `@JvmInline value class` with `private constructor` + `fun of(raw): Result<T>` that validates. One file per logical group.                                |
| `*UseCase`              | `core/port/inbound/`        | Inbound port. One application-level intent (`CreateAccountUseCase`, `DeleteAccountCascadeUseCase`). Never exposes framework types.                        |
| `*Command`              | `core/port/inbound/`        | Data class input to a UseCase. Fields are raw types (`String?`) — validation happens inside the service against value objects.                            |
| `*View`, `*Result`      | `core/port/inbound/`        | Data class output. Raw types in, raw types out; value objects live only inside the core boundary.                                                         |
| `*Repository`           | `core/port/outbound/`       | Outbound port for persistence. Implemented in `*-persistence`. Raw return types are OK (DB failures propagate as exceptions).                             |
| `*Port`                 | `core/port/outbound/`       | Outbound port for anything non-persistence: cross-BC lookups, notifications, external services. Implemented by `*Gateway` or `*Adapter`.                  |
| `*IdGenerator`          | `core/port/outbound/`       | Outbound port that produces new domain IDs. Implementation lives in `core/service/generator/` (pure) or outside.                                          |
| `*Service`              | `core/service/`             | UseCase implementation. Plain class, no framework. May depend on repositories and other ports.                                                            |
| `*CascadeService` / orchestrator | `core/service/`    | Core orchestrator that aggregates a TX-wrapped port + outbound side-effect ports. Owns step ordering for workflows that span TX and non-TX calls.         |

### Composition layer (`application`)

The composition root and **the only place where cross-cutting concerns live**. Knows about every BC and wires them
together. Responsibilities:

- **Entry point** — `Application.kt` with `main()` + `Application.module(config)`; `SystemClock`, `HealthRoutes`,
  `RequestErrorHandling` (maps unhandled exceptions to 500 with trace ID).
- **Configuration** — `config/` holds typed config loaders (`requiredString`, `optionalInt`, `JwtConfig`, `RedisConfig`,
  `TelemetryConfig`…) that parse `application.yml` with env-var overrides. Tests pass a `MapApplicationConfig` override.
- **Resources** — `src/main/resources/application.yml` (runtime) + `logback.xml` (logging pattern with `trace_id`,
  `span_id`, principal). Each `*-itest` keeps its own `application-itest.yml`.
- **Persistence bootstrap** — `db/Database.kt` (HikariCP pool, Flyway migrate at startup, JOOQ `DSLContext`) and
  `db/TransactionRunner.kt` (TX boundary primitive used by every `Transactional*UseCase`).
- **Wiring** — `wiring/` composition functions, `wiring/gateway/` cross-BC port implementations,
  `wiring/transactional/` TX-boundary wrappers (see tables below).
- **Infrastructure adapters** — in-process fallbacks such as `InMemoryAccountNotificationAdapter` live here; real
  transport-backed outbounds go to `*-out` modules instead (see Outbound adapters).
- **Security / auth** — Ktor `Authentication` plugin install, JWT/OAuth verifiers, `AuthenticatedPrincipal` extraction,
  `authenticate("auth") { ... }` route scoping. Auth *decisions* (what a role can do) belong in `*-core`; auth
  *enforcement* (token parsing, identity propagation) belongs here. (Not wired in this template — add when needed.)
- **Telemetry & observability** — OpenTelemetry setup (tracer provider, OTLP exporter, Ktor tracing plugin), HTTP
  request/response access logging with MDC (`trace_id`, `span_id`), metric collectors. (Not wired in this template.)
- **Rate limiting, CORS, request hooks** — `StatusPages`, `CORS`, `DoubleReceive`, rate-limit plugins are installed
  here; they sit above the BC routes.
- **Routing** — a single `routing { }` block registers every BC's routes + cross-BC endpoints (like `/signup` which
  spans account + product).

Cross-BC workflows with business decisions (step ordering, error policies, domain constants) do NOT live here — they
live in a `*-core` orchestrator service that `application` just wires up.

| Suffix / pattern        | Where                              | Meaning                                                                                                                                                   |
|-------------------------|------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| `buildXxxModule()` + `XxxWiring` | `application/wiring/`     | Composition function per BC. Instantiates repositories and services, returns a `*Wiring` data class exposing only UseCase interfaces.                     |
| `Transactional*UseCase` | `application/wiring/transactional/` | TX-boundary wrapper. **Zero business logic.** Opens a transaction, instantiates the service with repos bound to `txDsl`, delegates once, commits.         |
| `*Gateway`              | `application/wiring/gateway/`      | Cross-BC adapter: implements an outbound `*Port` from one BC by delegating to a `*UseCase` from another BC. Type conversion only. One method = one call.  |
| `InMemory*Adapter`, `*Adapter` | `application/notification/` etc. | Outbound port implementation for infrastructure (notification sink, stub storage). In a larger project these live in `*-out` modules.                     |

### Inbound adapters (`*-in`)

Drivers — they translate external requests (here: HTTP) into UseCase calls and translate `Result<T>` back into
transport responses. They are "dumb": deserialize → invoke → map. No business decisions, no branching on domain state,
no DB or external-service calls directly.

| Suffix / pattern        | Where                       | Meaning                                                                                                                                                   |
|-------------------------|-----------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| `*Routes.kt`, `*Route`  | `*-in/`                     | Ktor route function (`fun Route.accountRoutes(...)`). Deserializes, invokes a `*UseCase`, maps `Result<T>` to HTTP status + JSON.                          |
| `*Request`, `*Response` | `*-in/*HttpModels.kt`       | `@Serializable` DTOs for transport. Never leak into core.                                                                                                 |

### Outbound adapters (`*-out`)

Outbound adapters implement `*-core` `*Port` interfaces using a real external transport (HTTP, Redis, message broker,
S3, etc.). They live in `*-out` modules so core stays free of transport-specific code. See `account-out` in this
template for a live example (`HttpWebhookAccountNotificationAdapter`).

| Suffix / pattern        | Where                       | Meaning                                                                                                                                                   |
|-------------------------|-----------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| `Http*Adapter`          | `*-out/*/webhook/` etc.     | Posts to an external HTTP endpoint. Uses Ktor HttpClient. **Swallows transport errors** — fire-and-forget callers cannot undo a committed TX.             |
| `Redis*Adapter`         | `*-out/*/redis/`            | Redis-backed outbound (cache, distributed lock, rate-limit bucket). Uses Lettuce. (Not present in this template; shown here for completeness.)            |
| `S3*Adapter`, `*StorageAdapter` | `*-out/*/s3/`       | Object-storage writes via AWS SDK. (Not present in this template.)                                                                                        |
| `Stub*Adapter`          | `*-out/*/stub/`             | In-repo stub implementation used for local dev and itests (e.g., content-moderation stub that always APPROVES).                                           |
| `*Adapter` (generic)    | `*-out/`                    | Anything else that owns a specific external transport.                                                                                                    |

Note: `InMemory*Adapter` classes in `application/` (like `InMemoryAccountNotificationAdapter`) are the in-process
fallback used when no real outbound transport is configured — they intentionally live in `application` because they
don't own a real transport. When you add a real outbound, put it in `*-out` and switch the wiring.

### Persistence adapters (`*-persistence`)

Owns the SQL side of a BC: JOOQ-based repositories that implement `*Repository` outbound ports from `*-core`, the
table/column constants those repositories use, and the Flyway migrations that create the underlying schema. Every new
query lands here together with its matching index in a migration.

| Suffix / pattern        | Where                       | Meaning                                                                                                                                                   |
|-------------------------|-----------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| `Jooq*Repository`       | `*-persistence/`            | JOOQ implementation of a `*Repository` port. Uses constants from `JooqTables.kt`. Wraps blocking calls in `dbQuery { }`.                                  |
| `JooqTables.kt`         | `*-persistence/`            | `Table<*>` and `Field<T>` constants used by repositories — the only place raw table/column names appear.                                                  |
| `DbSupport.kt`          | `*-persistence/`            | Per-module `dbQuery { }` helper. Honors the `DbContext` coroutine marker: inside a JOOQ TX it stays on the calling thread, outside it hops to `Dispatchers.IO`. |
| `V<YYYYMMDDHHMMM>__<bc>_<desc>.sql` | `*-persistence/src/main/resources/db/migration/<bc>/` | Flyway migration. Versions are globally unique across all BCs.                                                   |

### Integration tests (`*-itest`)

| Suffix / pattern        | Where                       | Meaning                                                                                                                                                   |
|-------------------------|-----------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| `*ITest`                | `*-itest/src/test/kotlin/`  | Test class. Drives real HTTP against a real PostgreSQL (Testcontainers). No mocks of core interfaces.                                                     |
| `*ItestSupport.kt`      | `*-itest/src/test/kotlin/`  | Per-BC scenario harness: `runXxxHttpScenario { ... }`, seed helpers, JSON template matcher.                                                               |
| `requests/*.json`       | `*-itest/src/test/resources/` | Externalized request bodies — one file per test case, real values, runtime IDs as `{{PLACEHOLDER}}`.                                                     |
| `responses/*.json`      | `*-itest/src/test/resources/` | Expected response templates with wildcards (`{{ANY_STRING}}`, `{{ANY_NUMBER}}`) for unstable fields.                                                     |
| `db/init/*.sql`         | `*-itest/src/test/resources/` | Seed SQL parametrized with `?` placeholders, invoked from scenario helpers.                                                                              |

### Commons (`commons`)

Dependency-free toolbox shared by every `*-core`. Holds the `Result<T>` / `DomainError` error-channel plumbing, shared
value classes (`AccountId`, `ProductId`, `ListLimit`), the `Clock` abstraction used instead of `Instant.now()`, and
coroutine helpers (`DbContext`, `launchInherited`) that preserve transaction and tracing context. No framework code.

| Name                    | Meaning                                                                                                                                                   |
|-------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| `Result<T>`             | Sealed `Ok(value) \| Err(error)`. Return type of every UseCase and non-repository Port. Expected failures never throw.                                    |
| `DomainError`           | Sealed hierarchy: `ValidationError`, `NotFoundError`, `ConflictError`, `ForbiddenError`, `InternalError`. Mapped to HTTP status at the transport boundary.|
| `ErrorCodes`            | Centralized constants namespaced per BC (`ACCOUNT_NOT_FOUND`, `PRODUCT_VALIDATION_*`). Error codes are part of the HTTP contract.                          |
| `EntityId`, `AccountId` / `ProductId` | Shared ID value classes with `of(raw): Result<T>` validation. Avoid passing one entity's ID where another is expected.                     |
| `Clock`                 | Abstraction over wall-clock time. Services take `Clock`, not `Instant.now()` — makes tests deterministic.                                                 |
| `DbContext`             | `CoroutineContext` marker signalling "we're already inside a JOOQ TX on this thread" — prevents double-dispatching to `Dispatchers.IO`.                   |
| `launchInherited`       | Replacement for `launch { }` that forwards the caller's coroutine context (for trace propagation).                                                        |

## Architecture

See `docs/architecture/overview.md` and `.claude/skills/hexagonal-architecture/SKILL.md`.

## Local assistant skills

The repository includes local assistant skills in `.codex/skills/` and `.claude/skills/`:

- `hexagonal-architecture` — rules for module boundaries, ports/adapters, gateways, transaction wrappers, migrations, and integration tests.
- `documentation` — conventions for docs structure, frontmatter, feature plans, and archive workflow under `docs/`.
- `git-commit` — commit and push workflow with project-specific validation and commit message formatting.
- `skill-creator` — workflow and tooling for creating new skills or improving existing `SKILL.md` packages.
- `skill-judge` — review criteria for auditing skill quality against official patterns and best practices.
