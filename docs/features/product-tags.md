---
title: Product Tags
type: feature
status: in-progress
date: 2026-04-20
github-issue: 42
---

# Product Tags

## Context

Products currently have only a `name` and an `ownerAccountId`. Users running the demo have asked for a way to group and
filter products by free-form labels (e.g. `premium`, `deprecated`, `internal`). This plan adds a lightweight tagging
model owned by the `product` bounded context — no cross-BC implications, no new dependencies.

We deliberately avoid a separate tags BC: tags have no lifecycle of their own, no authoring UI, no validation beyond
"non-empty short string". They are strings attached to a product.

## Design

**Domain model** — one new value object `ProductTag` (`@JvmInline value class`, non-empty, max 32 chars,
`^[a-z0-9-]+$`). `Product` gains `val tags: List<ProductTag>`.

**HTTP contract**

```
POST /products
  request:  { "name": "...", "ownerAccountId": "...", "tags": ["premium", "beta"] }
  response (201): { "productId": "...", ..., "tags": ["premium", "beta"] }
  errors:
    400 PRODUCT_VALIDATION_TAG_TOO_LONG
    400 PRODUCT_VALIDATION_TAG_INVALID_CHARS

GET  /products?tag=premium            # filter by single tag, optional
```

**Persistence** — separate `product_tag` table (one row per (product, tag) pair) rather than a JSONB column, so we can
add a GIN index later if tag filtering becomes hot.

```sql
CREATE TABLE product_tag (
    product_id TEXT NOT NULL REFERENCES product(product_id) ON DELETE CASCADE,
    tag        TEXT NOT NULL,
    PRIMARY KEY (product_id, tag)
);
CREATE INDEX product_tag_tag_idx ON product_tag (tag);  -- for ?tag= filter
```

**Wiring** — `CreateProductCommand` and `ProductView` grow a `tags` field. `buildProductModule()` signature unchanged.
No gateways, no cross-BC calls.

## Files

| File                                                                                    | Action |
|-----------------------------------------------------------------------------------------|--------|
| `backend/product/product-core/.../domain/value/ProductValues.kt`                        | Modify (add `ProductTag`) |
| `backend/product/product-core/.../domain/model/ProductModels.kt`                        | Modify (add `tags`) |
| `backend/product/product-core/.../port/inbound/ProductUseCases.kt`                      | Modify (add `tags` to Command/View) |
| `backend/product/product-core/.../port/outbound/ProductRepository.kt`                   | Modify (`findByTag`) |
| `backend/product/product-core/.../service/CreateProductService.kt`                      | Modify (parse tags) |
| `backend/product/product-core/.../service/ListProductsService.kt`                       | Modify (honor tag filter) |
| `backend/product/product-persistence/.../JooqProductRepository.kt`                      | Modify (insert into `product_tag`, join on list) |
| `backend/product/product-persistence/.../JooqTables.kt`                                 | Modify (new constants) |
| `backend/product/product-persistence/.../db/migration/product/V202604210003__product_tags.sql` | Create |
| `backend/product/product-in/.../ProductRoutes.kt`                                       | Modify (accept `?tag=`) |
| `backend/product/product-in/.../ProductHttpModels.kt`                                   | Modify (add `tags`) |
| `backend/commons/.../error/ErrorCodes.kt`                                               | Modify (new codes) |
| `backend/product/product-itest/.../ProductTagsITest.kt`                                 | Create |
| `backend/product/product-itest/src/test/resources/requests/create_product_with_tags.json` | Create |
| `backend/product/product-itest/src/test/resources/responses/product_with_tags_expected.json` | Create |

## Implementation Order

1. ~~**Write failing itest** — `ProductTagsITest` covering create-with-tags, filter by `?tag=`, and validation
   errors for empty / too-long / invalid-chars tags. Runs red because nothing is implemented yet.~~ DONE
2. ~~**Domain: `ProductTag` value object + `Product.tags`** — validation, error codes in `commons`, model field.~~ DONE
3. ~~**Persistence: migration + `product_tag` table** — `V202604210003__product_tags.sql` with the tag index.~~ DONE
4. **Port + repository: persist and read tags** — extend `ProductRepository.save`/`findById` to cover the join table,
   add `findByTag(tag): List<Product>`. ← current
5. Service + route: surface `tags` in `CreateProductCommand` / `ProductView`, honor `?tag=` in `ListProductsService`.
6. Re-run itest → green, frontend / docs update.

## Verification

- `./gradlew build` — FAIL (itest from step 1 is red by design)
- `./gradlew :product:product-itest:test` — FAIL until step 5
- README endpoint table updated — pending

## Also Completed

_(nothing yet — will fill in at completion)_
