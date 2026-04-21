---
title: <Feature name>
type: feature
status: draft                 # draft | in-progress | completed | archived
date: YYYY-MM-DD              # creation date — do not update on every edit
github-issue:                 # optional
depends-on:                   # optional, blocker plan filename
archived-reason:              # only when status: archived
---

# <Feature name>

## Context

Problem statement and motivation. Who asked for it, what happens if we don't build it, links to related incidents or
strategic docs.

## Design

Domain model (entities, value objects, invariants), use cases, HTTP contract (endpoints / request / response / error
codes — this is the input to `*-itest` scenarios, write it before any Kotlin code), persistence (tables, indexes,
migrations), wiring changes (`buildXxxModule()` params, gateways, TX wrappers, route registrations).

## Files

| File                                                        | Action                  |
|-------------------------------------------------------------|-------------------------|
| `backend/<bc>/<bc>-core/.../port/inbound/FooUseCase.kt`     | Create                  |
| `backend/<bc>/<bc>-persistence/.../JooqFooRepository.kt`    | Create                  |
| `backend/application/.../Application.kt`                    | Modify (register route) |

## Implementation Order

Use strikethrough-DONE to mark completed steps (greppable via `grep "DONE" docs/features/`). The `← current` marker
shows the active step. Checkboxes are reserved for GitHub issue acceptance criteria.

1. ~~**Completed step**~~ DONE
2. **Current step** ← current
3. Pending step

## Verification

- `./gradlew build` — PASS / FAIL
- `./gradlew :<bc>:<bc>-itest:test` — PASS / FAIL
- Manual smoke test (if applicable)

## Also Completed

Unplanned work done during implementation — keeps the original plan accurate while documenting what actually shipped.
