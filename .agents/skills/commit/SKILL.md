---
name: commit
description: Commit work (and optionally merge into main) following AV-Movie conventions. Never commits directly on main; enforces feature branches and semantic --no-ff merges. Use whenever the user asks to commit, save, checkpoint, or commit + merge main - even if they don't mention conventions.
---

# AV-Movie Commit Workflow

## Branch Guardrail & Supported Commands

**Core Rule:** **NEVER commit directly on `main`.** Every feature, fix, or task must be committed on a dedicated branch (e.g. `feat/<kebab-case-name>`, `fix/<kebab-case-name>`, `chore/<kebab-case-name>`).

This skill supports two request modes:

### 1. Commit Only (default: "commit", "save", "checkpoint")
- **Already on a branch other than `main`:** Review, stage, and commit directly on that branch.
- **Currently on `main`:** Create and switch to a dedicated branch (`git checkout -b <type>/<name>`) before committing:
  1. **From the plan first:** If a plan file under `.agents/artifact/planning/<feature-name>.md` (or current session plan) corresponds to the changes, derive the branch name from it (e.g. `feat/home-anime-hot-section`).
  2. **Otherwise from code changes:** If no plan exists, infer `<type>/<kebab-case-name>` from `git status` and `git diff` when the scope and intent are clear.
  3. **When unsure, ask the user:** If the change scope is ambiguous or mixes unrelated work, **stop and ask the user directly** for the branch name instead of guessing.

### 2. Commit + Merge to `main` ("commit + merge", "commit and merge main")
1. Follow **Commit Only** rules first (ensure changes are committed on a non-`main` branch; create the branch first if currently on `main`).
2. Confirm the working tree is clean on that branch before switching (do not leave stray uncommitted changes behind unless intended).
3. Checkout `main` (`git checkout main`).
4. Merge with `--no-ff` and a **semantic merge commit message** (never rely on Git's bare default `"Merge branch '...' into main"`).

---

## Step 1 - Check Branch & Review Changes

1. Run `git branch --show-current`, `git status`, and `git diff --stat`, then `git diff` on relevant files.
2. If on `main`, resolve the target branch name per **Commit Only** rules above and switch (`git checkout -b <branch>`) before staging/committing.

## Step 2 - Stage Deliberately

- Stage files explicitly by path (`git add <file>`). Never run `git add -A` or `git add .` blindly from the repo root, and never use `git add -f`.
- If the working tree contains more than one unrelated logical change (e.g. a feature + an unrelated architecture refactor), propose splitting them into separate commits (or separate branches if appropriate).
- **Never stage:**
  - Secret/local config files (`local.properties`, `*.jks`, `*.keystore`)
  - Build outputs (`build/`, `.gradle/`)
  - Unrequested dependency changes in `gradle/libs.versions.toml` or `build.gradle` (dependency updates must be their own intentional commit).

## Step 3 - Verify the Staged Diff

Run `git diff --cached`. If nothing is staged, or only whitespace/trivial changes are staged, stop and confirm with the user before proceeding.

## Step 4 - Write the Commit Message

### Core Rules
1. **Golden Rule (Staged-only):** The commit message must describe **ONLY** what is currently in `git diff --cached`. Ignore earlier commits in the session and ignore unstaged modifications.
2. **Primary Driver Rule:** Identify the single primary reason for the change to pick one `[type]` and write the subject. Small supporting edits (imports, minor cleanup) are implicit—do not list all of them in the subject.
3. **Concise & Direct:** Default to a **subject-only** message. Only add bullet points in the body when you need to explain a non-obvious *why* (rationale, architectural trade-off), not *what* changed.

### Format

```text
[type] summary

- optional bullet explaining why (omit for straightforward changes)
```

- **`[type]`** (required):
  | Type | When to use |
  |---|---|
  | `[feat]` | New feature, screen, or capability |
  | `[fix]` | Bug fix |
  | `[ui]` | Compose UI / layout / styling adjustments with no logic change |
  | `[refactor]` | Code restructuring (Clean Architecture / MVVM adjustments) without behavior change |
  | `[perf]` | Performance optimization |
  | `[build]` | Gradle scripts, `libs.versions.toml`, ProGuard, SDK configuration |
  | `[chore]` | Housekeeping, rules (`AGENTS.md`), skill configs, formatting, cleanup |
  | `[test]` | Adding or updating unit/instrumented tests |
  | `[docs]` | Documentation only (`README.md`, code comments) |
  | `[revert]` | Revert a previous commit |

- **Length & Hygiene Caps:**
  - Subject line (`[type] summary`): **<= 72 characters**, no trailing period.
  - Body (if any): Exactly one blank line after subject, maximum **3 bullets** (`- ...`), each **<= 100 characters**, no trailing period.
  - Language: English (preferred) or Vietnamese (matching the user's request or context).

### Examples
- `[feat] add movie cast horizontal list on detail screen`
- `[refactor] create 'core' layer`
- `[refactor] Chuyển project về single module`
- `[fix] prevent duplicate paging requests on configuration change`
- `[chore] add commit skill workflow`

## Step 5 - Present and Commit

Before running the commit command, always display the target branch and summary in chat using this exact layout:

1. **TARGET BRANCH**: `<branch-name>` (note whether existing or newly created from `main`).

2. **STAGED FILES** table (fresh from `git diff --cached --name-status`, with status spelled out: `M` -> `modified`, `A` -> `new file`, `D` -> `deleted`, `R` -> `renamed`):

   **STAGED FILES**

   | Status | File |
   |:---:|:---|
   | modified | app/src/main/java/com/av/movie/... |
   | new file | app/src/main/java/com/av/movie/... |

3. **PROPOSED COMMIT MESSAGE** as a blockquote (`>`) with the subject line bolded:

   **PROPOSED COMMIT MESSAGE**

   > **[type] summary**
   >
   > - optional why bullet

   Directly under the blockquote, state: `✅ Commit message follows the commit convention`

4. Execute the commit on the non-`main` branch using a clean heredoc (or single-line `-m` when there is no body):

```bash
git commit --cleanup=strip -m "$(cat <<'EOF'
[type] summary
EOF
)"
```

*(Note: If `git commit` requires confirmation via tool approval dialog, run it in the same turn so the dialog serves as the single approval step. If running in auto-approve/bypass mode where `git commit` is not gated, present the table and message first, then wait for user approval before running `git commit`.)*

## Step 6 - Merge to `main` (only for "commit + merge" requests)

After the branch commit succeeds:

1. **Semantic Merge Commit Format:** Never use Git's bare default `"Merge branch '...' into main"`. Write a meaningful merge message describing the capability or fix being integrated:

```text
Merge <branch> into main: <concise semantic summary>

- optional bullet highlighting key changes or scope (max 3 bullets)
```

   - Subject line: **<= 72 characters** (or concise if `<branch>` is long, keeping the summary clear), no trailing period.
   - Example:
     `Merge feat/movie-detail-teaser-trailers into main: include official teasers in movie trailers`

2. Present **PROPOSED MERGE COMMIT MESSAGE** in chat (alongside Step 5 when running a combined `commit + merge` request, or right before merging), then execute:

```bash
git checkout main
git merge --no-ff <branch> -m "<semantic merge message>"
```

3. Keep `<branch>` locally unless the user explicitly asks to delete it.

## Step 7 - After Commit / Merge

Confirm the commit (and `--no-ff` merge, if requested) succeeded and any pre-commit/git hook passed. If a hook failed, fix the cause and return to Step 3—never bypass with `--no-verify`.

## Forbidden - No Exceptions

- **Never commit directly on `main`:** Always create or work on a dedicated non-`main` branch.
- **Never use fast-forward or bare default merge messages on `main`:** Always use `git merge --no-ff` with an explicit semantic `-m` message.
- **No AI signatures:** Never include `Co-Authored-By`, `Generated with...`, or any AI attribution lines.
- **No `--no-verify`:** Never bypass git hooks.
- **No accidental dependency ride-alongs:** Never include unrelated `gradle/libs.versions.toml` changes in a feature/refactor commit.
