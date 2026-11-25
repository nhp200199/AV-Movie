---
name: verify
description: Verify an AV-Movie feature on Android using Maestro with build-integrity checks, planning-vs-codebase auditing, incremental re-verification of only affected test cases, and QC-friendly HTML reports with actual screenshots, bug reproduction videos, and filtered device logs on failures. Use whenever the user asks to verify or test a feature (e.g., "verify tính năng", "verify giúp", "verify lại", "kiểm thử feature", "chạy Maestro verify", "verify <feature>"). Not for Gradle unit tests or pure code reviews.
---

# AV-Movie Feature Verification (`verify`)

Verify an implemented feature end-to-end on Android with Maestro while enforcing build integrity, planning alignment, incremental re-runs, QC-readable documentation, and zero-commit verification artifacts.

## Output Workspace (Never Commit)

All verification artifacts live under `.agents/verify/<feature-name>/` (ignored by `.gitignore`):

```text
.agents/verify/<feature-name>/
├── testcases.md            # QC-facing Markdown test cases (100% plain language, NO code/tech jargon)
├── impact-map.json         # Dev-only mapping: TC-NNN -> requirement, affected_files, maestro flow
├── state.json              # Last verified APK SHA-256, commit, file hashes, latest TC results
├── flows/                  # Maestro YAML flows (never referenced in QC testcases/report)
├── runs/<YYYYMMDD_HHMMSS>/ # Per-run TC artifacts: maestro-output/, filtered.log, actual.png, repro.mp4
└── report.html             # QC-friendly HTML report (plain text + bug logs ONLY for FAIL cases)
```

> **CRITICAL:** Never commit or `git add` (and never `git add -f`) anything inside `.agents/verify/`.

For schema details, Maestro flow authoring tips, and log-filtering rules, read [references/maestro-and-logging.md](references/maestro-and-logging.md).

---

## QC-First Writing Rule (STRICT — NO EXCEPTIONS)

`testcases.md` and `report.html` are written **primarily for QC / human reviewers**:

- **ABSOLUTELY NO programming terminology** in TC title, precondition, steps, expected, or actual (no `ViewModel`, `StateFlow`, `NavType`, `payload`, `clearState`, `index 0`, `nested scroll`, `back-stack`, `API`, `pre-populated`, `testTag`, `composable`, `Option A`, `enum`, `grid`, etc.).
- **ABSOLUTELY NO code file paths, class names, resource/testTag IDs, or YAML flow paths** in `testcases.md` or in `report.html` test case columns (e.g., never mention `MovieDetailScreen.kt`, `movie_detail_poster`, `TC-001.yaml`, or `R1..R7`).
- Describe everything in **plain, natural words about what a real user does and sees on the phone screen** (matching the user's language, e.g., Vietnamese when requested in Vietnamese).
- **Single allowed exception:** In `report.html`, **ONLY failed (`FAIL`) test cases** include the collapsible bug-inspection log section (filtered device log + failure trace) alongside actual screenshots and the bug reproduction video (`repro.mp4`). `PASS` test cases must NOT display technical logs.
- All dev/incremental tracking metadata (`affected_files`, `flow`, `requirement`) belongs strictly in `impact-map.json`, NEVER in `testcases.md`.

---

## Mandatory 5-Step Workflow

Determine `<feature-name>` from the user request (prefer matching an existing `.agents/artifact/planning/<feature-name>.md` or `.agents/verify/<feature-name>/`, otherwise concise kebab-case).

### Step 1 — Build Integrity Check (Gate)

Verification is **meaningless if the installed build is identical to the previously verified build** or does not match the current local APK.

Run the read-only build check first:

```bash
sh .agents/skills/verify/scripts/check-build.sh "<feature-name>"
```

(`check-build.sh` automatically checks both Gradle's `app/build/outputs/apk/debug/app-debug.apk` and Android Studio's `app/build/intermediates/apk/debug/app-debug.apk`, selecting whichever is newest.)

Check the `key=value` output and exit code:
- **Exit `10` (`differs_from_last_verified=false`)**: **STOP IMMEDIATELY.** Tell the user the installed APK SHA-256 matches the last verified build (show short SHA-256, previous commit, and previous verify timestamp). Ask the user to rebuild & install a new APK, or explicitly confirm if they want to force re-verify on the same build (`--force`).
- **Exit `11` (`device_matches_local=false` or `app=missing`)**: **STOP.** Explain that the device does not have the latest local APK installed. Offer to build/install the APK, then re-run `check-build.sh`.
- **Exit `12` (`local_apk_missing=true` or `local_apk_stale=true`)**: **STOP.** Local APK is missing or older than recently edited files under `app/src/`. Offer to rebuild (`./gradlew assembleDebug`) and install onto the device, then re-run `check-build.sh`.
- **Exit `13` (`devices!=1`)**: **STOP.** Ask the user to connect/boot a single Android device or emulator (or specify `ANDROID_SERIAL=<serial>`).
- **Exit `0`**: Build is fresh, matches the device, and differs from the previous verified build (or is the first run). Proceed to Step 2.

---

### Step 2 — Cross-Check Codebase vs Planning (Gate)

Look for `.agents/artifact/planning/<feature-name>.md` (also check closely named files under `.agents/artifact/planning/` if `<feature-name>` differs slightly).

- **If a planning file exists:**
  1. Read all requirements (`R1..Rn`), planned files (added/modified/removed), UI specs, and "Behavior vs baseline".
  2. Inspect the actual codebase files and `git diff` / `git status` for the feature.
  3. Compare every requirement against actual code.
  4. **If ANY mismatch, missing requirement, or unexpected drift is found:** **STOP IMMEDIATELY.** Present a concise comparison table (`Requirement | Planning | Codebase | Status`) and ask the user whether to fix the code, update the plan, or explicitly override and continue. Do NOT proceed until the user decides.
- **If NO planning file exists:**
  - Emit a clear warning in chat:
    `⚠️ Không tìm thấy file planning tại .agents/artifact/planning/<feature-name>.md — bỏ qua bước đối chiếu planning và sẽ xây dựng test case trực tiếp từ codebase.`
  - Continue to Step 3.

---

### Step 3 — Author / Update QC Test Cases & Dev Impact Map (Never Committed)

Create or update **two separate files** under `.agents/verify/<feature-name>/`:

#### 3a. QC-Facing `testcases.md` (100% plain language, zero code/tech jargon)

Derive test cases from the planning file if available, otherwise from the codebase. Use Vietnamese keys (`Điều kiện`, `Các bước`, `Kết quả mong đợi`, `Kết quả thực tế`, `Trạng thái`) for Vietnamese requests, or English keys (`Precondition`, `Steps`, `Expected`, `Actual`, `Status`) for English requests:

```markdown
# Danh sách Test Case: <Tên tính năng dễ hiểu>

## TC-001 <Tiêu đề mô tả ngắn gọn bằng ngôn ngữ người dùng>
- Điều kiện: <trạng thái ban đầu dễ hiểu, không dùng thuật ngữ kỹ thuật>
- Các bước:
  1. <thao tác người dùng 1>
  2. <thao tác người dùng 2>
- Kết quả mong đợi: <những gì người dùng nhìn thấy trên màn hình>
- Kết quả thực tế: Chưa chạy
- Trạng thái: NOT RUN
```

- On a **re-verify**, preserve existing unaffected TCs and their previous actual/status — only add new TCs or edit TCs whose behavior changed.
- Share a clickable `file://` link to `.agents/verify/<feature-name>/testcases.md` in chat so QC/user can review it.

#### 3b. Dev-Only `impact-map.json` (Powers Incremental Re-verify)

Store all technical mapping strictly in `.agents/verify/<feature-name>/impact-map.json`:

```json
{
  "feature": "<feature-name>",
  "planning": ".agents/artifact/planning/<feature-name>.md",
  "testcases": {
    "TC-001": {
      "requirement": "R2, R3",
      "flow": ".agents/verify/<feature-name>/flows/TC-001.yaml",
      "affected_files": [
        "app/src/main/java/com/av/movie/..."
      ]
    }
  }
}
```

Write Maestro flows under `.agents/verify/<feature-name>/flows/TC-NNN.yaml` (using Maestro MCP `list_devices` -> `inspect_screen` when discovering UI hierarchy / `testTag` IDs).

---

### Step 4 — Incremental Scope Selection & Maestro Execution

#### 4a. Strictly Select ONLY Affected Test Cases

Run the impact analyzer before executing any Maestro flow:

```bash
python3 .agents/skills/verify/scripts/select-affected.py --feature "<feature-name>"
```

Pass `--full` **ONLY IF** the user explicitly requested a full run (e.g., *"chạy full test"*, *"verify toàn bộ"*, *"full regression"*).

- **ABSOLUTE RULE:** When code of an already-verified feature changes and the user asks to re-verify, **ONLY run TCs marked `RUN`** (affected by changed files in `impact-map.json`, changed flows/subflows, newly added `NOT RUN` TCs, or previously `FAIL`/`BLOCKED` TCs). **NEVER re-run unaffected previously-`PASS` TCs** unless the user explicitly asked for a full test!
- Print a brief **Impact Summary** in chat before execution showing changed files, TCs to **RUN**, and TCs **CARRIED OVER**.

#### 4b. Execute Selected TCs with Maestro

Generate one run timestamp `RUN_ID` (e.g., `20261125_081900`) and execute each selected TC via `run-tc.sh` (one TC at a time):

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
2. Records Android screen video (`adb shell screenrecord`) into `repro.mp4`.
3. Runs `maestro test --device <serial> --test-output-dir <run-dir>/<TC>/maestro-output <flow.yaml>`.
4. Stops `screenrecord` cleanly (`SIGINT`), pulls `repro.mp4`, and captures `actual.png` at the end of the flow.
5. On **PASS**: removes `repro.mp4` by default (pass `--keep-pass-video` to keep) and writes QC-friendly `summary.json`.
6. On **FAIL**: keeps `repro.mp4`, `actual.png` + Maestro screenshots, and runs `scripts/filter-log.py` to generate `filtered.log` and `summary.json`.

---

### Step 5 — Update Test Cases, Persist State & Export QC HTML Report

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
1. Merges newly run TCs with carried-over `PASS` TCs from `state.json`.
2. Updates `Kết quả thực tế` / `Actual` and `Trạng thái` / `Status` in `.agents/verify/<feature-name>/testcases.md` using plain QC wording.
3. Updates `.agents/verify/<feature-name>/state.json` with `last_verified_apk_sha256`, `last_verified_commit`, current tracked `file_hashes`, and per-TC latest results.
4. Generates `.agents/verify/<feature-name>/report.html` for QC:
   - Clean, jargon-free test case table (`ID`, `Test case`, `Điều kiện`, `Các bước`, `Kết quả mong đợi`, `Kết quả thực tế`, `Trạng thái`, `Bằng chứng`).
   - **PASS cases:** actual screenshot thumbnail (click to zoom) only — no technical logs or code paths.
   - **FAIL cases:** actual screenshot(s), inline `<video controls>` bug reproduction video, and collapsible **Log kiểm tra lỗi** (failure detail + filtered device log) for bug inspection.

Finish by replying concisely in chat with Pass / Fail / Carried-over totals, key failure cause (if any), and clickable `file://` links to `testcases.md` and `report.html`. Never read `report.html` back into context.