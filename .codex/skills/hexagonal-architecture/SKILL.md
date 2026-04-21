---
name: hexagonal-architecture
description: >
  Hexagonal (ports & adapters) module architecture rules for this Kotlin modular monolith.
  Use this skill whenever working with bounded context modules — creating new BCs, adding
  services/ports/adapters/repositories, wiring cross-context dependencies in `application`,
  writing integration tests, adding library dependencies, or creating Flyway migrations.
  Also use when reviewing PRs for architectural compliance, refactoring module structure,
  or when someone asks about dependency direction, core purity, transaction boundaries,
  or the gateway/orchestrator patterns. Trigger even for seemingly simple tasks like
  "add a new endpoint" or "create a repository" — the module placement rules apply.
---

# Hexagonal Module Architecture Rules

These rules define how code is organized across bounded context modules. The goal is to keep domain logic framework-free
and testable, with clear dependency direction from adapters toward core.

## When to use

- Creating a new bounded context / entity module
- Adding a service, port, adapter, or repository
- Wiring cross-context dependencies in `application`
- Writing or reviewing integration tests (`*-itest`)
- Adding external library dependencies
- Creating or modifying Flyway migrations
- Reviewing pull requests for architectural compliance

---

## 1. Module structure per entity

Every bounded context named `<entity>` requires these Gradle modules:

| Module                 | Role                                                                  | Depends on                |
|------------------------|-----------------------------------------------------------------------|---------------------------|
| `<entity>-core`        | Domain models, use-cases, ports (interfaces)                          | Only `commons`            |
| `<entity>-in`          | Inbound adapters (HTTP routes, WS, jobs, consumers)                   | `<entity>-core`           |
| `<entity>-out`         | Outbound adapters (Redis, HTTP clients, brokers, S3) — only if needed | `<entity>-core`           |
| `<entity>-persistence` | DB repositories, jOOQ mapping, Flyway migrations                      | `<entity>-core`           |
| `<entity>-itest`       | Integration tests (real infra, no core mocks)                         | All above + `application` |

---

## 2. Dependency rules (hard constraints)

1. **Core depends only on `commons`**. Never on adapters, `application`, frameworks, or other entities.
2. **Adapters depend on core**. `-in`, `-out`, `-persistence` all point towards `-core`.
3. **No sideways dependencies**. Entity A adapter must not depend on Entity B adapter.
4. **Cross-entity access goes through core ports only**, wired in `application`.
5. **External library coordinates come from `buildSrc` convention plugins only**. Module `build.gradle.kts` may declare
   only `project(...)` dependencies. If a module needs a new external library, create or extend a convention plugin.

---

## 3. Core purity rules

### 3.1 Minimal dependencies

Core must remain framework-minimal and testable without infrastructure.

**Allowed in core:** Kotlin stdlib, `kotlinx-datetime`, domain data structures.

**Forbidden in core:** Ktor/Spring, DB/ORM libraries (jOOQ/Exposed/Hibernate), Redis clients, HTTP clients, JSON
libraries, framework-specific types in port signatures.

### 3.2 Third-party dependencies in Core (controlled exception)

Using external libraries in `*-core` is allowed **only** when:

- the library significantly reduces implementation cost/complexity for business logic,
- there is no reasonable native alternative with comparable delivery cost,
- the library is actively maintained with no known critical/high vulnerabilities.

Rules:

- keep usage behind domain-level abstractions, do not leak library-specific types through port contracts,
- prefer minimal dependency surface,
- dependency coordinates managed via `buildSrc` convention plugins.

### 3.3 Domain validation boundary (hard rule)

- `-in` adapters **only deserialize** transport payloads and headers.
- All validation of **user-provided input** happens in `*-core` domain value objects.
- Each user-editable field has a **dedicated value object** with self-validation and explicit max length.
- Shared value objects may live in `commons` **only when reused across multiple entities**.

### 3.4 No primitives in domain models (hard rule)

- **Every field** in a domain model (`*Models.kt`) **must** be a value object. Raw primitives (`String`, `Long`, `Int`,
  `Boolean`, `Instant`) are **forbidden** as model fields.
- This prevents type confusion (e.g. passing `organizationId` where `gameId` is expected — both `String`), and
  guarantees validation at the type level.
- Collections of value objects are allowed: `List<RosterId>`, `Set<ImageUrl>`.
- Value objects live in `*-core/domain/value/*Values.kt`, never in `*Models.kt`.
- Each value object is a `@JvmInline value class` with `private constructor` and a companion
  `fun of(raw: ...): Result<T>` that validates input.

---

## 4. Ports and adapters

### 4.1 Inbound ports (UseCases)

- Name: `*UseCase` (e.g., `PostLedgerBatchUseCase`)
- Location: `port/inbound/`
- Represent one application-level intent, not a technical action
- Must not expose framework-specific types (HTTP, WS, DB, JSON)

Adapters (`-in`) are responsible for: mapping transport input → UseCase input, invoking `*UseCase`, mapping results back
to transport responses.

### 4.2 Outbound ports

- Interfaces for repositories, caches, external services, brokers
- Location: `port/outbound/`
- Adapters (`-out`, `-persistence`) implement these

### 4.3 Adapter simplicity (mandatory)

- Adapters must be "dumb": translation, serialization, transport I/O only.
- No business decisions, policy branching, or domain invariants in adapters.
- If behavior affects business outcome, move it to `*-core`.
- **Priority**: adapter simplicity beats core dependency-minimalism when in conflict.

### 4.4 Port return type contract (mandatory)

- All methods in **inbound ports** (`*UseCase`) and **outbound ports** (`*Port`) must return `Result<T>`.
- Never return raw types (`T`, `T?`, `List<T>`) from UseCase or Port methods — wrap in `Result<T>`.
- This ensures uniform error handling across module and bounded context boundaries.
- **Only persistence repositories** (`*Repository` in `*-persistence` modules) are exempt — they may return raw types.
  Infrastructure errors propagate as exceptions, caught at the transport layer.
- **Fire-and-forget methods** (metrics recording, async notifications, logging) may return `Unit` — wrapping in
  `Result<Unit>` when the caller never inspects the result is pointless.
- All other outbound ports (`*Port`, `*Storage`, `*Generator`) whose results are consumed by the caller must return
  `Result<T>`.

### 4.5 Coroutine contract (mandatory)

- All port methods must be `suspend`. No blocking methods in port interfaces.
- Use `launchInherited()` instead of raw `launch{}`/`async{}` to preserve trace context.
- Never use `GlobalScope` in business flows.

### 4.6 Tracing and error logging (mandatory)

- `trace_id` must have a single source of truth in request scope (request call attributes, not MDC).
- All error handlers must log full stack traces.
- Error responses must include `trace_id`, `errorCode`, `errorMessage`.
- `HTTP RESPONSE` logging must happen for both success and failure paths, exactly once per request.

---

## 5. Inter-module communication

### 5.1 Composition root (`application` module)

`application` acts as the **composition root** for the modular monolith.

Rules:

- **All wiring/DI happens in `application`** (Ktor plugins, routing, module bindings).
- Core modules **must not** depend on `application`.
- Cross-entity workflows that contain business decisions (step ordering, error policies, domain constants) must live in
  `*-core` as services with outbound ports. `application` only instantiates and wires — never contains business logic.

`application` may depend on: any `*-core`, any adapters, shared technical modules.

#### Application package structure

- **`application/wiring/`** — `buildXxxModule()` functions (composition root)
- **`application/wiring/gateway/`** — cross-context port implementations (`*Gateway` classes implementing `*Port`
  interfaces): type conversion + delegation to foreign BC UseCases. One port method = one UseCase call.
- **`application/wiring/transactional/`** — `Transactional*UseCase` TX boundary wrappers

Infrastructure adapters (S3, Redis clients, HTTP clients) must not live in `application/` — they belong in `*-out`
modules.

### 5.2 Cross-context outbound port pattern (mandatory)

When a `*-core` service needs to invoke operations from another bounded context:

1. **Core defines an outbound port** (`*Port` interface) using only its own domain types in `port/outbound/`.
2. **`application/wiring/gateway/` implements the gateway** (`*Gateway` class): must implement a `*Port` interface.
   Converts domain types → commands/calls of the foreign BC's UseCases, then delegates.
3. **The gateway contains no business logic** — only type conversion + delegation.
4. **One port method = one UseCase call.** Each gateway method delegates to exactly one UseCase method. If a port method
   needs to call two UseCases (e.g., `EnsureLedgerAccountUseCase` + `PostLedgerBatchUseCase`), that is orchestration —
   split into two separate port methods and move the sequencing to the core orchestrator. A gateway that calls
   `ensureAccount()` then `postBatch()` in a single method is violating this rule even if the calls seem like "setup +
   action" — each UseCase is a separate concern.
5. Protocol-level translation constants (message types, labels) may appear in the gateway; **business decisions** must
   live in core.
6. **Infrastructure adapters** (S3, Redis, HTTP clients) must not live in `application/` — they belong in `*-out`.

Pattern:

```kotlin
// organization-core: port/outbound/
interface OrganizationDisbandPort {
    suspend fun cascadeDisband(orgId: OrganizationId, orgName: OrganizationName): Result<Unit>
}

// application/wiring/gateway/
class OrganizationDisbandGateway(
    private val calendarUseCase: DeleteCalendarEventsUseCase,
) : OrganizationDisbandPort {
    override suspend fun cascadeDisband(orgId: OrganizationId, orgName: OrganizationName): Result<Unit> {
        // type conversion + delegation only, no business decisions
        calendarUseCase.deleteByOrganization(orgId.value)
        return Ok(Unit)
    }
}
```

### 5.3 Between entities (Bounded Contexts)

- Entity A references **only the interface** from entity B, never B's adapters.
- `application` binds B's adapter implementation to B's port.
- Cross-context direct DB access is forbidden: no cross-context SQL joins, no reading/writing tables owned by another
  BC.

### 5.4 Between modules of the same entity

- `-in`, `-out`, `-persistence` communicate **only through core ports**.
- Adapters may share helper code **inside their own module only**.

### 5.5 Public endpoint rate limiting (mandatory)

- Rate limiting is a cross-cutting technical policy: `application` / `-in` boundary, not `*-core`.
- Exceeded limit → `429 Too Many Requests`.
- Policies configurable via `application.yml`.
- Public identity extraction must be spoof-safe (trusted proxy IP list).
- Prefer distributed storage (Redis) for counters; local in-memory only as degradation fallback.

---

## 6. Package layout

### 6.1 Core package structure

```
<entity>-core/
  domain/model/    *Models.kt files (entities, aggregates)
  domain/value/    *Values.kt files (value objects, constrained primitives)
  port/inbound/    *UseCase interfaces
  port/outbound/   *Repository, *Port interfaces
  service/         UseCase implementations
```

Hard rules:

- `domain/model` must not contain value objects
- `domain/value` must not contain entities/aggregates
- File naming: `*Models.kt` for models, `*Values.kt` for value objects
- Do not mix model and value content in one file
- New code imports `domain.model.*` or `domain.value.*` directly

### 6.2 Adapter package structure

`<entity>-in`: `http/`, `ws/`, `job/`, `consumer/`
`<entity>-out`: `http/`, `redis/`, `broker/`, `s3/`
`<entity>-persistence`: `sql/` or `jooq/` — repository implementations

**jOOQ rule:** for multi-table queries, always use table aliases and fully-qualified column references. No `select *`,
no ambiguous columns.

### 6.3 Context boundary ownership (mandatory)

- Each bounded context owns only its own aggregates, invariants, and use-cases.
- One context must not embed another context's domain models/use-cases.
- Cross-context collaboration through core ports and composition in `application`.

### 6.4 Backward compatibility aliases (transitional)

Root `domain` typealiases allowed only as a migration bridge. Place in dedicated files (`DomainModelAliases.kt`), remove
after migration.

---

## 7. Database migrations

- Location: `<entity>/<entity>-persistence/src/main/resources/db/migration/<entity>/`
- Format: `V<YYYYMMDDHHMMM>__<entity>_<description>.sql`
- Versions must be globally unique (shared Flyway history)
- Never edit applied migrations, only append new ones
- `application` configures Flyway with explicit multi-location list
- Repeatable scripts: `R__<context>_<object>.sql`
- Squashing allowed only before first stable production release
- **Index discipline**: every new query in `*-persistence` must have matching indexes. When writing a new query — verify
  indexes exist, add a migration if missing. When adding an index — verify it covers an actual query. No orphan indexes,
  no unindexed WHERE/JOIN/ORDER BY columns on large tables.

---

## 8. Transaction boundaries

### 8.1 Ownership

- Transactions owned by `application` module, never by `*-core`.
- Core must remain deterministic and testable without a database.

### 8.2 Default boundary

- One UseCase invocation = one transaction boundary (default).

### 8.3 Cross-entity workflows

- Business logic (step ordering, error policies, domain constants) belongs in a `*-core` service with outbound ports.
  `application` only wires and provides TX boundaries.
- Prefer eventual consistency through domain events + outbox.

### 8.4 Append-only rule

- Append-only contexts (audit/economy/event journals): writes are append-only.
- Corrections via compensating/reversal entries, never in-place edits/deletes.

### 8.5 Transactional UseCase wrappers (mandatory)

Location: `application/wiring/transactional/`. Naming: `Transactional<UseCase>UseCase`.

Hard rules:

- Implements the same `*UseCase` interface as the core service it wraps.
- Inside `transactionRunner.run { txDsl -> }`, creates tx-scoped adapter instances using `txDsl`.
- Constructor-injected repos **must not** be used inside the TX block — only tx-scoped instances.
- Delegates business logic to core service constructed with tx-scoped adapters.
- Must not contain business logic — only TX boundary management and adapter wiring.

Pattern:

```kotlin
class TransactionalFooUseCase(
    private val transactionRunner: TransactionRunner,
) : FooUseCase {
    override suspend fun foo(command: FooCommand): Result<T> =
        transactionRunner.run { txDsl ->
            val txRepo = JooqBarRepository(txDsl)
            val service = FooService(repository = txRepo)
            service.foo(command)
        }
}
```

### 8.6 Core orchestrator pattern (mandatory when TX + cross-BC side effects)

When a UseCase needs a transactional primary action followed by a non-transactional cross-BC side effect (e.g., create
entity in TX, then provision resource in another BC), use a **core orchestrator** in `*-core/service/`.

Hard rules:

- **Orchestrator lives in `*-core`**, implements `*UseCase` interface.
- Aggregates the primary service (or TX-wrapped UseCase) and one or more outbound ports for side effects.
- **Owns all business policy**: error handling (fatal vs non-fatal), step ordering, conditional logic, domain constants.
- TX wrapper wraps only the primary service. Orchestrator sits on top — cross-BC port calls happen **outside** the
  primary TX.
- Late-init port injection is allowed when initialization order requires it (circular dependency breaking).

Pattern:

```kotlin
// *-core/service/
class CreateFooOrchestrator(
    private val createFooUseCase: CreateFooUseCase,  // TX-wrapped primary service
) : CreateFooUseCase {
    var sideEffectPort: FooCrossBcPort? = null

    override suspend fun create(command: CreateFooCommand): Result<FooId> {
        val result = createFooUseCase.create(command)  // runs inside TX

        // Cross-BC side effect — outside TX, non-fatal
        if (result is Result.Ok && sideEffectPort != null) {
            try {
                sideEffectPort!!.doSideEffect(result.value)
            } catch (e: Exception) {
                logger.warn("Side effect failed for {}: {}", result.value, e.message)
            }
        }
        return result
    }
}
```

Wiring in `application`:

```kotlin
val txCreateFoo = TransactionalCreateFooUseCase(transactionRunner)  // pure TX wrapper
val orchestrator = CreateFooOrchestrator(txCreateFoo)               // business policy in core
orchestrator.sideEffectPort = FooCrossBcGateway(otherBcUseCase)     // late-init after other BC built
// expose orchestrator as the CreateFooUseCase binding
```

Anti-pattern — do NOT put this in `application`:

```kotlin
// ❌ WRONG — business logic in TX wrapper
class TransactionalCreateFooUseCase(...) : CreateFooUseCase {
    override suspend fun create(command: CreateFooCommand): Result<FooId> {
        val result = transactionRunner.run { ... }
        if (result is Result.Ok) {                    // conditional logic
            try { port.doSideEffect(result.value) }   // side effect
            catch (e: Exception) { logger.warn(...) } // error policy
        }
        return result
    }
}
```

### 8.7 Naming convention for orchestrators, services, and wrappers

| Pattern                       | Class name                   | File name                      | Location                            |
|-------------------------------|------------------------------|--------------------------------|-------------------------------------|
| Core orchestrator (§8.6)      | `*Orchestrator`              | `*Orchestrator.kt`             | `*-core/service/`                   |
| Pure service (single concern) | `*Service`                   | `*Service.kt`                  | `*-core/service/`                   |
| TX wrapper                    | `Transactional*UseCase`      | `Transactional*UseCases.kt`    | `application/wiring/transactional/` |
| Distributed lock decorator    | `DistributedLocking*UseCase` | in `Transactional*UseCases.kt` | `application/wiring/transactional/` |
| Cross-BC gateway              | `*Gateway`                   | `*Gateway.kt`                  | `application/wiring/gateway/`       |

Hard rules:

- Orchestrator name **must** end with `Orchestrator` — never `Service` or `UseCase`.
- `*Service` is reserved for single-concern business logic without cross-BC awareness.
- Orchestrators implement a `*UseCase` interface (same as the service they orchestrate).
- Orchestrators live in `*-core/service/` alongside regular services.

### 8.8 Outbox rule

- Persist business state and outbox record **in the same transaction**.

---

## 9. Integration tests

### 9.1 Protocol coverage (mandatory)

- `*-itest` validates inbound adapters through real transport (HTTP, WS, etc.), not direct service calls.
- At least one success + one failure scenario per public endpoint.
- Direct core service testing is unit/component testing, not protocol coverage.

### 9.2 No core-interface mocks in `*-itest` (strict)

- Do not mock/stub/fake any `*-core` interfaces (`*UseCase`, outbound ports) in `*-itest`.
- Execute through real adapter wiring: `*-in` → `*-core` services → `*-out`/`*-persistence`.
- Real infra via Testcontainers (PostgreSQL, Redis).
- Unit/component tests in `*-core` may use test doubles.

### 9.3 Scenario-first test structure (mandatory)

- Test classes are scenario-focused (Given/When/Then style).
- No technical wiring noise in scenario files — move to `*ItestSupport.kt`, `*Fixture.kt`.

### 9.4 Test resources (mandatory)

Layout:

- `src/test/resources/application-itest.yml`
- `src/test/resources/infra/itest-containers.properties`
- `src/test/resources/requests/*.json`
- `src/test/resources/responses/*.json`
- `src/test/resources/db/init/*.sql`

Rules:

- Externalize request/response payloads to files, not inline strings.
- Response templates must reflect real API JSON structure.
- Use wildcard placeholders only for genuinely unstable fields (`{{ANY_STRING}}`, `{{ANY_NUMBER}}`).
- Structural JSON matching against templates, not substring checks.

---

## 10. Anti-patterns (forbidden)

### Core pollution

- ❌ Core depends on Ktor/Spring/DB libraries/Redis/HTTP clients
- ❌ Core exposes framework types in port signatures

### Leaky abstractions

- ❌ UseCases returning ORM models
- ❌ Adapters passing raw DB rows into core
- ❌ UseCase or cross-context Port methods returning raw types (`T`, `T?`, `List<T>`) instead of `Result<T>` (
  repositories exempt)
- ❌ Raw primitives (`String`, `Long`, `Int`, `Boolean`, `Instant`) as domain model fields — wrap in value objects

### Business logic in adapters

- ❌ Validation/invariants in `-in` controllers
- ❌ Business rules in persistence repositories
- ❌ Public endpoints without rate limiting

### Adapter-to-adapter calls

- ❌ `-in` calling `-persistence` directly (bypassing ports)
- ❌ Any adapter calling another entity's adapter

### Sideways module dependencies

- ❌ Entity A core depending on Entity B adapters
- ❌ Entity A persistence depending on Entity B persistence

### Transaction leaks

- ❌ Core opening/committing transactions
- ❌ Using constructor-injected repos inside `transactionRunner.run { }` while ignoring `txDsl`
- ❌ Mixing TX boundary wiring with orchestration logic in one class

### Domain package violations

- ❌ Value objects in `domain/model`, entities in `domain/value`
- ❌ New code importing root `domain` aliases instead of `model/value`

### ITest violations

- ❌ Bypassing `-in` protocol adapters in `*-itest`
- ❌ Mocking core interfaces in `*-itest`
- ❌ Large inline JSON/SQL in scenario files
- ❌ Missing `application-itest.yml` or resource separation

### Business logic in `application` (forbidden)

- ❌ Cascade step ordering or error handling policies in `application/`
- ❌ Domain message type constants in `application/` without being defined in `*-core`
- ❌ Domain text formatting logic in `application/`
- ❌ Domain business constants (default values, codes, names) in `application/` — must live in `*-core`
- ❌ Pre-read strategies in `application/`
- ❌ Cross-context orchestration class in `application` instead of `*-core` service + outbound ports
- ❌ Decorator/wrapper UseCase in `application/` that adds business behavior (error policies, side effects, conditional
  logic) around a core UseCase — move to `*-core` service with outbound ports
- ❌ TX wrapper that calls cross-BC ports after TX completes (side effects with error policy) — use core orchestrator
  pattern (§8.6) instead
- ❌ Infrastructure adapters (S3, Redis, HTTP clients) in `application/` instead of `*-out`
- ❌ Gateway method calling multiple UseCases — even "setup + action" pairs like `ensureAccount()` + `postBatch()` count
  as two calls. Split into two port methods, orchestrate in core.
- ❌ Gateway class not implementing a `*Port` interface
- ✅ Type conversion in `application/wiring/gateway/` (protocol translation)
- ✅ `Transactional*UseCase` in `application/wiring/transactional/` (TX boundary only)
- ✅ Core orchestrator in `*-core/service/` that aggregates TX-wrapped UseCase + outbound ports for cross-BC side
  effects (§8.6)
- ✅ Late-wiring cross-context ports via setter on core orchestrator when initialization order requires it

---

## Validation checklist

When creating or reviewing code, verify:

- [ ] Core has zero framework imports
- [ ] All port methods are `suspend`; UseCases and cross-context Ports return `Result<T>`
- [ ] Adapters contain no business logic
- [ ] No adapter-to-adapter calls (only through core ports)
- [ ] No cross-entity adapter dependencies
- [ ] External deps come from `buildSrc` convention plugins
- [ ] Value objects in `domain/value/`, models in `domain/model/`
- [ ] No raw primitives in domain models — every field is a value object (§3.4)
- [ ] Transactions owned by `application`, not core
- [ ] Flyway version is globally unique with entity prefix
- [ ] New code imports `domain.model.*` or `domain.value.*` directly
- [ ] Gateways implement `*Port` interfaces, one method = one UseCase call
- [ ] Infrastructure adapters live in `*-out`, not in `application/`
- [ ] TX wrappers contain zero business logic (no conditionals, no error policies, no side effects)
- [ ] Cross-BC side effects after TX use core orchestrator pattern (§8.6), not TX wrapper logic
- [ ] Every query in `*-persistence` has matching indexes; no orphan indexes
