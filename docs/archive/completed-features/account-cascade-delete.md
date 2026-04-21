---
title: Account Cascade Delete with Post-Commit Notification
type: feature
status: completed
date: 2026-04-15
github-issue: 38
---

# Account Cascade Delete with Post-Commit Notification

## Context

`POST /accounts` and `GET /accounts/{id}` already existed, but there was no way to delete an account. A deletion also
has to remove every product owned by that account — otherwise `product.owner_account_id` would point at a ghost — and
has to notify an external system so downstream services (billing, search index) can react. The notification is
fire-and-forget: if the webhook is down we do not undo the deletion.

This plan introduces the first **core orchestrator** in the template — a pattern for workflows that mix a
transactional DB write with a non-transactional side effect.

## Design

**Orchestrator** — `DeleteAccountCascadeService` in `account-core/service/`. Aggregates two outbound ports:

- `DeleteAccountWithProductsPort` — TX-wrapped write, implemented in `application/wiring/transactional/` so the account
  delete + the product delete commit together.
- `AccountNotificationPort` — fire-and-forget, implemented by an in-memory adapter in `application/notification/` for
  local dev / itests, and an HTTP-webhook adapter in `account-out/` for real deployments.

**Sequencing.** Core owns the order: TX first, notification only if the TX succeeded. A failure in the notification
does NOT undo the deletion (TX is already committed). A failure in the TX prevents notification (nothing to announce).

**HTTP contract**

```
DELETE /accounts/{accountId}
  response (200): { "accountId": "...", "productsArchived": <int> }
  errors:
    404 ACCOUNT_NOT_FOUND
```

**Persistence** — no new tables. `JooqAccountRepository` gains `deleteById`; `JooqProductRepository` gains
`deleteByOwner(ownerAccountId) : Int`.

**Outbound adapter** — new `account-out` module (first in the template). `HttpWebhookAccountNotificationAdapter` uses
Ktor HttpClient to POST `{"event":"account.deleted","accountId":"...","productsArchived":N,"at":"..."}`. Transport
errors are logged and swallowed. A new `client-conventions` Gradle plugin carries the HTTP-client dependencies.

**Wiring toggle** — `app.notification.accountDeletedWebhookUrl` in `application.yml`. If empty → `InMemoryAccountNotificationAdapter`
(fallback, used by itests); if set → `HttpWebhookAccountNotificationAdapter`. Core is oblivious — it just sees
`AccountNotificationPort`.

## Files

| File                                                                                              | Action |
|---------------------------------------------------------------------------------------------------|--------|
| `backend/account/account-core/.../port/inbound/DeleteAccountCascadeUseCase.kt`                    | Create |
| `backend/account/account-core/.../port/outbound/DeleteAccountWithProductsPort.kt`                 | Create |
| `backend/account/account-core/.../port/outbound/AccountNotificationPort.kt`                       | Create |
| `backend/account/account-core/.../port/outbound/AccountRepository.kt`                             | Modify (`deleteById`) |
| `backend/account/account-core/.../service/DeleteAccountCascadeService.kt`                         | Create |
| `backend/product/product-core/.../port/outbound/ProductRepository.kt`                             | Modify (`deleteByOwner`) |
| `backend/account/account-persistence/.../JooqAccountRepository.kt`                                | Modify |
| `backend/product/product-persistence/.../JooqProductRepository.kt`                                | Modify |
| `backend/account/account-in/.../AccountRoutes.kt`                                                 | Modify (`DELETE /accounts/{id}`) |
| `backend/account/account-in/.../AccountHttpModels.kt`                                             | Modify (response DTO) |
| `backend/application/.../wiring/transactional/TransactionalDeleteAccountWithProductsUseCase.kt`   | Create |
| `backend/application/.../notification/NotificationStore.kt`                                       | Create |
| `backend/application/.../notification/InMemoryAccountNotificationAdapter.kt`                      | Create |
| `backend/application/.../wiring/AccountWiring.kt`                                                 | Modify |
| `backend/application/.../Application.kt`                                                          | Modify (conditional adapter selection) |
| `backend/application/src/main/resources/application.yml`                                          | Modify (webhook URL) |
| `backend/buildSrc/src/main/kotlin/client-conventions.gradle.kts`                                  | Create |
| `backend/account/account-out/build.gradle.kts`                                                    | Create |
| `backend/account/account-out/.../webhook/HttpWebhookAccountNotificationAdapter.kt`                | Create |
| `backend/settings.gradle.kts`                                                                     | Modify (include `account-out`) |
| `backend/account/account-itest/.../DeleteAccountCascadeITest.kt`                                  | Create |
| `backend/account/account-itest/.../HttpWebhookAccountDeletionITest.kt`                            | Create |
| `backend/account/account-itest/src/test/resources/db/init/seed_product.sql`                       | Create |
| `backend/account/account-itest/src/test/resources/responses/delete_account_cascade_expected.json` | Create |

## Implementation Order

1. ~~**Write failing itest** — `DeleteAccountCascadeITest` with happy-path (both deleted, one notification) and
   not-found (404, no notification) cases. Red because nothing exists yet.~~ DONE
2. ~~**Core: orchestrator + ports** — `DeleteAccountCascadeUseCase`, `DeleteAccountWithProductsPort`,
   `AccountNotificationPort`, `DeleteAccountCascadeService`.~~ DONE
3. ~~**Persistence: delete helpers** — `deleteById` on account, `deleteByOwner` on product.~~ DONE
4. ~~**Application: TX wrapper + in-memory adapter + wiring**~~ DONE
5. ~~**Route: `DELETE /accounts/{accountId}` → 200 / 404**~~ DONE
6. ~~**Outbound: `account-out` + `client-conventions` + HTTP webhook adapter**~~ DONE
7. ~~**Wiring toggle by `app.notification.accountDeletedWebhookUrl`**~~ DONE
8. ~~**Second itest** — `HttpWebhookAccountDeletionITest` with a stub Netty server on an ephemeral port, asserts the
   POSTed payload.~~ DONE

## Verification

- `./gradlew build` — PASS
- `./gradlew test` — PASS (8 itest scenarios across `account-itest` and `product-itest`, all green)
- Manual run: `docker-compose up -d postgres && ./gradlew :application:run`, then
  `curl -X DELETE http://localhost:8080/accounts/<id>` — returns 200 with the expected body.

## Also Completed

- `TransactionRunner` gained a `Result.Err` → throw → rollback → unwrap bridge so core services that return
  `Result.Err` inside a TX trigger a JOOQ rollback instead of a silent commit. This was unplanned but discovered while
  verifying the rollback test for `/signup` in the prior plan.
- README's "Naming glossary" split into separate Inbound / Outbound / Persistence sections to accommodate the new
  `*-out` module category.
