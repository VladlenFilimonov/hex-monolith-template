---
name: documentation
description: >
  Project documentation conventions, templates, and lifecycle management.
  Use this skill whenever creating, editing, or reviewing any markdown documentation
  in the repository — feature plans, architecture docs, specs, guides, design docs,
  ADRs, or audits. Also use when someone asks about doc structure, naming conventions,
  frontmatter format, progress tracking, or how to organize new documentation.
  Trigger on any doc-related task: "write a plan", "create an audit", "add frontmatter",
  "what template should I use", "how do we track progress", even if the user doesn't
  explicitly mention "documentation conventions".
---

# Documentation Conventions

## Directory Structure

```
docs/
  architecture/       # System design docs, ADRs, schema, permissions
  archive/            # Superseded/obsolete docs (non-feature)
    completed-features/  # Feature plans with status: completed
  audits/             # Architecture/security/performance audits
  features/           # ACTIVE feature plans only (draft, in-progress)
  guides/             # How-to guides (manual testing, onboarding)
  roadmap/            # Long-term roadmap docs
  specs/              # Use cases, user stories, monetization specs
```

Rules:

- `docs/features/` contains only **active** plans (`draft` or `in-progress`). When a plan reaches `completed` → move to
  `docs/archive/completed-features/`. When `archived` → move to `docs/archive/`.
- Never leave completed or archived plans in `docs/features/` — it must reflect current work only.

## File Basics

- **Naming:** kebab-case only (`auction-image-library.md`). No UPPER_CASE, snake_case, or prefixes like `PLAN_`.
- **Language:** English. Russian only in UI copy, i18n keys, user story acceptance criteria.
- **Dates:** ISO 8601 (`2026-03-27`), never relative.

## Frontmatter

Every document starts with YAML frontmatter:

```yaml
---
title: Auction Image Library
type: feature | architecture | spec | guide | design | adr | audit
status: draft | in-progress | completed | archived
date: 2026-03-27
---
```

The `type` determines which lifecycle and structure template applies. The `date` is the creation date — don't update it
on every edit.

## Document Types

The `type` field determines the expected section structure. The key project-specific type is `feature` — see the full
template below. For other types (`architecture`, `spec`, `guide`, `design`, `adr`), use the standard structure
appropriate for the type — no project-specific template needed.

### `feature` — implementation plans

This is the most structured type because it tracks implementation lifecycle:

```markdown
# {title}

## Context

Problem statement, motivation.

## Design

Domain model, use cases, API, persistence, wiring.

## Frontend

UI changes, UX flow.

## Files

| File | Action |
|------|--------|
| `path/to/file` | Create / Modify / Delete |

## Implementation Order

1. ~~**Completed step**~~ DONE
2. **Current step** ← current
3. Pending step

## Verification

- `./gradlew build` — PASS / FAIL

## Also Completed

- Unplanned work done during implementation
```

---

## Feature Plan Lifecycle

### Statuses

`draft` → `in-progress` → `completed` → `archived`

| Status        | Trigger                                     |
|---------------|---------------------------------------------|
| `draft`       | Plan created                                |
| `in-progress` | First code commit                           |
| `completed`   | All verification passes                     |
| `archived`    | Superseded or code significantly refactored |

When archiving, add `archived-reason:` to frontmatter.

### Feature Frontmatter

```yaml
---
title: Auction Image Library
type: feature
status: draft
date: 2026-03-27
github-issue: 106                                  # optional
depends-on: auction-lot-images.md                  # optional, blocker plan
archived-reason: superseded by auction-presets.md   # only when archived
---
```

### Progress Tracking

Use strikethrough-DONE in `## Implementation Order` — this is the project standard. The `DONE` suffix is greppable
across all plans (`grep "DONE" docs/features/`). The optional `← current` marker shows the active step. Checkboxes
`- [ ]` / `- [x]` are reserved for GitHub issue acceptance criteria only.

### Scope Changes

Work completed outside the original plan goes in `## Also Completed` — keeps the original plan accurate while
documenting what actually shipped.

### GitHub Issues Companion

Large plans (3+ steps or multiple developers) get a companion `{name}-issues.md` in the same directory. The plan stays
design-focused; the companion has issue details with acceptance criteria, priorities, and estimates.

### Completion Criteria

A plan is `completed` when: all Implementation Order steps are DONE, all Verification items show PASS, frontmatter
status is updated, and companion issues (if any) are closed.

---

## Audit Lifecycle

### Audit Types

| Type           | Focus                                       | Trigger                 |
|----------------|---------------------------------------------|-------------------------|
| `architecture` | Hexagonal boundaries, dependency directions | New BC created          |
| `code-quality` | Complexity, duplication, naming             | Large feature completed |
| `security`     | Auth, validation, secrets, rate limiting    | Security rule added     |
| `performance`  | Query efficiency, N+1, caching              | Performance incident    |

### Statuses

`scheduled` → `in-progress` → `findings-published` → `remediation-in-progress` → `closed`

### Audit Frontmatter

```yaml
---
title: Application Module Audit
type: audit
status: findings-published
date: 2026-03-20
audit-type: architecture
scope: backend/application/
rules-applied:
  - .agents/skills/hexagonal-architecture/SKILL.md
triggered-by: post-feature:reward-distribution-refactor
---
```

### Severity Levels

| Severity     | Action                                        |
|--------------|-----------------------------------------------|
| `CRITICAL`   | Breaks correctness/security — fix immediately |
| `MODERATE`   | Violates rules — fix this sprint              |
| `MINOR`      | Suboptimal — fix when touching the code       |
| `BORDERLINE` | Accepted with documented rationale            |

### Finding Format

Each finding in `## Violations` gets: sequential ID (V1, V2...), title with severity, file:line reference, code snippet,
and the rule violated with link to the skill file.

### Audit Structure

```markdown
# {title}

## Summary
| Severity | Count |
|----------|-------|

## Violations
### V1: ... — SEVERITY

## Borderline
Accepted violations with rationale.

## Fix Plan
Inline for small fixes, or link to a separate feature plan.

## Remediation Log
| Finding | Fix | PR/Commit | Date |
|---------|-----|-----------|------|
```

Small fixes (1-3 findings) go inline. Larger remediation gets a separate feature plan. Status moves to `closed` when all
non-BORDERLINE findings are addressed.

### Cadence

Event-driven, not calendar-based. Trigger when: new BC created, large feature completed, new architectural rule added,
or after an incident. Document the trigger in `triggered-by:`.
