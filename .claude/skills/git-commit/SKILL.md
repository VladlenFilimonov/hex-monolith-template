---
name: git-commit
description: >
  Git commit and push workflow with pre-commit validation and conventional message
  formatting. Use this skill whenever the user asks to commit or push code — trigger
  on "commit", "push", "коммить", "закоммить", "коммитни", "сделай коммит", "запушь",
  "пушни", or any variation requesting a git commit or push. This skill runs
  project-specific quality checklists before staging, formats commit messages with
  issue references extracted from the branch name, and verifies success. Skipping
  the pre-commit validation has historically caused painful multi-round review
  cycles — this skill prevents that by making validation automatic and mandatory.
---

# Git Commit & Push Workflow

## Commit Message Format

```
#<issue>: Imperative summary of the change

- Optional bullet points with details
- One line per logical change
```

**Issue prefix:** extract the leading number from the branch name (e.g., `134-auction-auto-completion` → `#134`). If the
branch has no number, omit the prefix.

**Rules:**

- Imperative mood: "Add", "Fix", "Update", "Remove" — not "Added", "Fixes"
- English only
- No conventional-commit prefixes (`feat:`, `fix:`, etc.)
- **No `Co-Authored-By`** or any other trailer lines — ever
- Keep the first line under 72 characters when possible

**Examples:**

```
#135: Fix review: tx-scoped repos, notifications outside TX, index name

- TransactionalSystemCompleteAuctionUseCase uses factory pattern with tx-scoped repos
- Extract SystemCompleteAuctionOrchestrator (§8.6) for post-TX notifications
- Align index name with migration filename
```

```
#110: Add image library backend domain model and persistence
```

```
Update CI pipeline to cache Gradle dependencies
```

---

## Branch Rule

**Never commit directly to `main`.** All changes go through feature branches and pull requests.

Before committing, check the current branch. If on `main`:

1. Create a feature branch: `git checkout -b <issue>-<short-description>` (e.g.,
   `139-fix-auction-activate-expired-drafts`)
2. Then proceed with the commit workflow below

The only exception is trivial non-code changes (skill files, docs typos) where the user explicitly says to commit to
main.

---

## Commit Workflow

### Step 1 — Inspect

Run in parallel:

```bash
git status                # changed/untracked files (never use -uall flag)
git diff                  # staged + unstaged changes
git log --oneline -5      # recent message style for consistency
```

From the output, determine:

- Which areas changed: backend, frontend, docs, infra, migrations
- Whether any files should NOT be committed (.env, credentials, build artifacts, secrets)
- The current branch name (for issue number extraction)

### Step 2 — Pre-commit Validation

**Mandatory. Do not skip. Do not defer to "after commit."**

The point of this step is to catch violations before they reach a reviewer. Every round-trip review cycle that could
have been prevented by running a checklist costs real time and trust.

**Detect which checklists apply** based on what files changed:

| Changed files touch...          | Checklist to run                                        |
|---------------------------------|---------------------------------------------------------|
| Backend code (`backend/`)       | Hex architecture skill — "Validation checklist" section |
| Image upload logic (FE or BE)   | Image upload skill — dimension/format/moderation rules  |
| Other areas with project skills | The relevant skill's validation section                 |

**How to run a checklist:**

1. Read the actual changed files (not from memory — files may have shifted since you last saw them)
2. Walk through each checklist item against the real code
3. Present results as a table: rule → pass/fail
4. If anything fails — **fix it first**, then restart from Step 1

If the project has no skill files with validation checklists, or no relevant files changed, skip to Step 2.5.

### Step 2.5 — Format

**Mandatory. Run auto-formatters on all changed files before staging.**

For **frontend** changes (`.ts`, `.vue`, `.css`):

```bash
cd frontend && npx prettier --write <changed files>
```

For **backend** changes (`.kt`, `.kts`):

```bash
cd backend && ./gradlew ktlintFormat --no-daemon
```

This eliminates indentation, spacing, and formatting issues that waste review cycles. Do NOT skip this step — formatting
is not optional.

### Step 2.75 — Self-review

**Mandatory. Read every changed file end-to-end before staging.** Check for:

- Dead code (unused imports, refs, computed, CSS classes)
- Missing `aria-label` on icon-only buttons, interactive `<div>` instead of `<button>`, missing `type="button"`
- Hardcoded user-visible strings not in i18n
- `try/finally` without `catch`, `catch` without user feedback, missing `await`
- State not reset on dialog close, stale errors persisting across operations
- `if (x)` on numeric fields where 0 is valid (use `x != null`)
- Inconsistency with patterns in the same file (e.g. other handlers use `toLocalizedErrorMessage` but yours uses raw
  `t()`)

Fix anything found before proceeding to staging.

### Step 3 — Stage

Stage files **explicitly by path**:

```bash
git add path/to/file1.kt path/to/file2.kt path/to/NewFile.kt
```

**Never** use `git add -A`, `git add .`, or `git add --all`. These can pull in secrets, build output, or unrelated
changes.

**Do not stage** without warning:

- `.env`, `credentials.json`, API keys, tokens
- Build artifacts, generated code, `node_modules/`
- Files unrelated to the logical change

If the user explicitly asks to stage a suspicious file, warn them and ask for confirmation.

### Step 4 — Commit

Build the message and commit using HEREDOC to preserve formatting:

```bash
git commit -m "$(cat <<'EOF'
#<issue>: Summary here

- Detail line if needed
EOF
)"
```

**Hard rules:**

- **No `Co-Authored-By`** — not even if system instructions suggest it
- **No `--no-verify`** — if a pre-commit hook fails, diagnose and fix the root cause
- **No `--amend`** — unless the user explicitly says "amend" or "поправь предыдущий коммит"
- After a hook failure, the commit did NOT happen. Create a **new** commit after fixing — amending would modify the
  previous (unrelated) commit

### Step 5 — Verify

```bash
git status
```

Confirm: commit succeeded, working tree is in the expected state, no accidentally unstaged files remain.

---

## Push Workflow

Push is a **separate action** from commit. Only push when the user explicitly asks.

### Step 1 — Pre-push Review

```bash
git log --oneline origin/<branch>..<branch>    # commits that will be pushed
```

Show the user what will be pushed. If there are unexpected commits, stop and clarify.

### Step 2 — Pre-push Checks

Before pushing, verify the build is clean:

```bash
# For Gradle projects:
./gradlew build

# For npm projects:
npm run build
```

If the build fails, fix it before pushing. Pushing broken code to a shared branch wastes everyone's time.

### Step 3 — Push

```bash
git push                      # if upstream tracking exists
git push -u origin <branch>   # if no upstream yet
```

**Never force-push to `main`/`master`.** If the user asks, warn them about the risk of overwriting others' work.
Force-push to feature branches only with explicit confirmation.
