---
name: verify
description: Verify an AV-Movie feature on Android using Maestro with build-integrity checks, planning-vs-codebase auditing, incremental re-verification of only affected test cases, and rich HTML reports with actual screenshots, bug reproduction videos, and filtered device logs. Use whenever the user asks to verify or test a feature (e.g., "verify tính năng", "verify giúp", "verify lại", "kiểm thử feature", "chạy Maestro verify", "verify <feature>"). Not for Gradle unit tests or pure code reviews.
---

# AV-Movie Feature Verification (`verify`)

Verify an implemented feature end-to-end on Android with Maestro while enforcing build integrity, planning alignment, incremental re-runs, and zero-commit verification artifacts.

## Output Workspace (Never Commit)

All verification artifacts live under `.agents/verify/<feature-name>/` (ignored by `.gitignore`):

```text
.agents/verify/<feature-name>/
├── state.json              # Last verified APK SHA-256, commit, file hashes, TC impact map & latest statuses
├── testcases.md            # Viewable Markdown test cases (Precondition, Steps, Expected, Actual, Status)
├── flows/                  # Generated Maestro YAML flows (when no committed flow exists in .maestro/)
├── runs/<YYYYMMDD_HHMMSS>/ # Per-run TC artifacts: maestro-output/, filtered.log, actual.png, repro.mp4
└── report.html             # Self-contained/local HTML report (table, screenshots, videos, filtered logs)
```

> **CRITICAL:** Never commit or `git add` (and never `git add -f`) anything inside `.agents/verify/`.

For full schema details, Maestro flow authoring tips, and log-filtering rules, read [references/maestro-and-logging.md](references/maestro-and-logging.md).

---

## Mandatory 5-Step Workflow

Determine `<feature-name>` from the user request (prefer matching an existing `.agents/artifact/planning/<feature-name>.md` or `.agents/verify/<feature-name>/`, otherwise concise kebab-case).

### Step 1 — Build Integrity Check (Gate)

Verification is **meaningless if the installed build is identical to the previously verified build** or does not match the current local APK.

Run the read-only build check first:

```bash
sh .agents/skills/verify/scripts/check-build.sh "<feature-name>"
```

Check the `key=value` output and exit code:
- **Exit `10` (`differs_from_last_verified=false`)**: **STOP IMMEDIATELY.** Tell the user the installed APK SHA-256 matches the last verified build (show short SHA-256, previous commit, and previous verify timestamp). Ask the user to rebuild & install a new APK, or explicitly confirm if they want to force re-verify on the same build (`--force`).
- **Exit `11` (`device_matches_local=false` or `app=missing`)**: **STOP.** Explain that the device does not have the latest local APK installed. Offer to run `./gradlew assembleDebug` (if needed) and `adb install -r app/build/outputs/apk/debug/app-debug.apk`, then re-run `check-build.sh`.
- **Exit `12` (`local_apk_missing=true` or `local_apk_stale=true`)**: **STOP.** Local APK is missing or older than recently edited files under `app/src/`. Offer to rebuild with `./gradlew assembleDebug` and install onto the device, then re-run `check-build.sh`.
- **Exit `13` (`devices!=1`)**: **STOP.** Ask the user to connect/boot a single Android device or emulator (or specify `ANDROID_SERIAL=<serial>`).
- **Exit `0`**: Build is fresh, matches the device, and differs from the previous verified build (or is the first run). Proceed to Step 2.

---

### Step 2 — Cross-Check Codebase vs Planning (Gate)

Look for `.agents/artifact/planning/<feature-name>.md` (also check closely named files under `.agents/artifact/planning/` if `<feature-name>` differs slightly).

- **If a planning file exists:**
  1. Read all requirements (`R1..Rn`), planned files (added/modified/removed), UI components/`TestTags`, and "Behavior vs baseline".
  2. Inspect the actual codebase files and `git diff` / `git status` for the feature.
  3. Compare every requirement against actual code.
  4. **If ANY mismatch, missing requirement, or unexpected drift is found:** **STOP IMMEDIATELY.** Present a concise comparison table (`Requirement | Planning | Codebase | Status`) and ask the user whether to fix the code, update the plan, or explicitly override and continue. Do NOT proceed until the user decides.
- **If NO planning file exists:**
  - Emit a clear warning in chat:
    `⚠️ Không tìm thấy file planning tại .agents/artifact/planning/<feature-name>.md — bỏ qua bước đối chiếu planning và sẽ xây dựng test case trực tiếp từ codebase.`
  - Continue to Step 3.

---

### Step 3 — Author / Update Test Cases (Viewable, Never Committed)

Create or update `.agents/verify/<feature-name>/testcases.md`.

- **Source priority:** Derive test cases from the planning file (`R1..Rn` + edge cases). If no planning file exists, derive from the feature's codebase and recent `git diff`.
- **Required format per test case** (keep field keys exact so scripts parse them cleanly):

```markdown
# Test Cases: <Feature Title>

- Feature: <feature-name>
- Planning: .agents/artifact/planning/<feature-name>.md (hoặc `None`)

## TC-001 <Short observable title>
- Requirement: R1
- Affected Files: app/src/main/java/com/av/movie/..., .maestro/.../flow.yaml
- Maestro Flow: .maestro/.../flow.yaml
- Precondition: <exact initial state & prerequisites>
- Steps:
  1. <user action 1>
  2. <user action 2>
- Expected: <concrete observable UI / state expectation>
- Actual: NOT RUN
- Status: NOT RUN
```

- **Strict rules:**
  - Every TC MUST specify `Affected Files` (exact relative paths of screens, ViewModels, repositories, shared components, resources, and its Maestro flow) — this powers incremental re-verify.
  - Reuse existing flows under `.maestro/` when they cover the TC; otherwise write flow files under `.agents/verify/<feature-name>/flows/TC-NNN.yaml`. Use Maestro MCP (`list_devices` -> `inspect_screen`) to discover view hierarchy / `testTag` IDs before writing new flows.
  - On a **re-verify**, preserve existing unaffected TCs and their previous `Actual`/`Status` — only add new TCs or edit TCs whose requirements changed.
  - Share a clickable `file://` link to `.agents/verify/<feature-name>/testcases.md` in chat so the user can view it.

---

### Step 4 — Incremental Scope Selection & Maestro Execution

#### 4a. Strictly Select ONLY Affected Test Cases

Run the impact analyzer before executing any Maestro flow:

```bash
python3 .agents/skills/verify/scripts/select-affected.py --feature "<feature-name>"
```

Pass `--full` **ONLY IF** the user explicitly requested a full run (e.g., *"chạy full test"*, *"verify toàn bộ"*, *"full regression"*).

- **ABSOLUTE RULE:** When code of an already-verified feature changes and the user asks to re-verify, **ONLY run TCs marked `RUN`** (affected by changed files, changed flows/subflows, newly added `NOT RUN` TCs, or previously `FAIL`/`BLOCKED` TCs). **NEVER re-run unaffected previously-`PASS` TCs** unless the user explicitly asked for a full test!
- If `select-affected.py` detects a shared/root file change (e.g., `MainActivity.kt`, `AVMovieNavGraph.kt`, or a shared subflow) that affects all TCs, explain which shared file triggered it before running.
- Print a brief **Impact Summary** in chat before execution:
  - Changed files since last verify
  - TCs to **RUN** (with reason)
  - TCs **CARRIED OVER** (`PASS` retained from previous run)

#### 4b. Execute Selected TCs with Maestro

Generate one run timestamp `RUN_ID=$(date +%Y%m%d_%H%M%S)` and execute each selected TC via `run-tc.sh` (one TC at a time):

```bash
sh .agents/skills/verify/scripts/run-tc.sh \
  --feature "<feature-name>" \
  --run-id "$RUN_ID" \
  --tc "TC-001" \
  --flow "<path/to/flow.yaml>" \
  --device "<serial>"
```

What `run-tc.sh` does automatically per TC:
1. Auto-detects `JAVA_HOME` (Homebrew OpenJDK / Android Studio JBR) for `maestro test`.
2. Records the Android screen (`adb shell screenrecord`) during the entire flow into `repro.mp4`.
3. Runs `maestro test --device <serial> --test-output-dir <run-dir>/<TC>/maestro-output <flow.yaml>`.
4. Stops `screenrecord` cleanly (`SIGINT`), pulls `repro.mp4`, and captures `actual.png` at the end of the flow (in addition to Maestro's failure screenshots).
5. On **PASS**: removes `repro.mp4` by default (pass `--keep-pass-video` to keep) and writes `summary.json`.
6. On **FAIL**: keeps `repro.mp4`, `actual.png` + Maestro screenshots, and automatically runs `scripts/filter-log.py` on Maestro's `device-logcat.txt` + `commands.json` + `maestro.log` to produce `filtered.log` and `summary.json`.

---

### Step 5 — Update Test Cases, Persist State & Export HTML Report

After all selected TCs finish:

```bash
python3 .agents/skills/verify/scripts/render-report.py \
  --feature "<feature-name>" \
  --run-id "$RUN_ID" \
  --apk-sha256 "<device_apk_sha256>" \
  --device "<device_model> (Android <android_version>)" \
  --plan-status "<matched|no-plan|overridden>"
```

(Pass `--embed-video` only if the user asks for a single portable HTML file with embedded base64 video.)

`render-report.py` automatically:
1. Merges the new run's results (`RUN` TCs) with carried-over `PASS` TCs from `state.json`.
2. Updates `Actual` and `Status` inside `.agents/verify/<feature-name>/testcases.md`.
3. Updates `.agents/verify/<feature-name>/state.json` with `last_verified_apk_sha256`, `last_verified_commit`, current tracked `file_hashes`, and per-TC latest results/evidence paths.
4. Generates `.agents/verify/<feature-name>/report.html` containing:
   - Run metadata (build SHA-256 vs previous verified SHA-256, mode: Full vs Incremental, device, timestamp).
   - Summary stats & interactive filters (`All`, `FAIL`, `PASS`, `Re-run only`).
   - Complete test case table (`Precondition`, `Steps`, `Expected`, `Actual`, `Status`, `Evidence`).
   - For every **FAIL** TC: Maestro failure box, compressed actual screenshot(s) with zoom lightbox, inline `<video controls>` bug reproduction video, and filtered device log (`FATAL EXCEPTION`, `AndroidRuntime`, app PID logs, OkHttp network summary & error bodies).

Finish by replying concisely in chat with:
- Pass / Fail / Carried-over totals.
- Key failures (if any) with the concise root-cause clue from `filtered.log`.
- Clickable `file://` links to `.agents/verify/<feature-name>/testcases.md` and `.agents/verify/<feature-name>/report.html`.
- Never read `report.html` back into context (it embeds base64 images).