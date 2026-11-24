#!/usr/bin/env python3
"""Incremental impact analyzer for AV-Movie verification.

Determines which test cases in .agents/verify/<feature>/testcases.md must be
re-run based on file changes since the last verified run, while preserving
unaffected previously-PASS test cases (strictly avoiding full test re-runs
unless --full is explicitly requested).
"""

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
from pathlib import Path
from typing import Dict, List, Optional, Set, Tuple


TC_HEADING_RE = re.compile(r"^##\s+(TC-\d+)\s+(.*)$")
FIELD_RE = re.compile(r"^-\s+([A-Za-z ]+?):\s*(.*)$")
RUN_FLOW_INLINE_RE = re.compile(r"^\s*-\s*runFlow:\s*['\"]?([^'\"#\s]+\.ya?ml)['\"]?")
RUN_FLOW_FILE_RE = re.compile(r"^\s*file:\s*['\"]?([^'\"#\s]+\.ya?ml)['\"]?")


def sha256_file(path: Path) -> Optional[str]:
    if not path.is_file():
        return None
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def normalize_rel(p: str, repo_root: Path) -> str:
    cleaned = p.strip().strip("`").strip()
    if not cleaned:
        return ""
    candidate = Path(cleaned)
    if candidate.is_absolute():
        try:
            return candidate.resolve().relative_to(repo_root.resolve()).as_posix()
        except ValueError:
            return candidate.as_posix()
    return Path(os.path.normpath(cleaned)).as_posix()


def parse_testcases(md_path: Path, repo_root: Path) -> List[dict]:
    if not md_path.is_file():
        raise FileNotFoundError(f"Missing testcase file: {md_path}")

    cases: List[dict] = []
    current: Optional[dict] = None
    active_field: Optional[str] = None

    for raw_line in md_path.read_text(encoding="utf-8").splitlines():
        m_head = TC_HEADING_RE.match(raw_line)
        if m_head:
            if current:
                cases.append(current)
            current = {
                "id": m_head.group(1).strip(),
                "title": m_head.group(2).strip(),
                "requirement": "",
                "affected_files": [],
                "flow": "",
                "precondition": "",
                "steps": [],
                "expected": "",
                "actual": "NOT RUN",
                "status": "NOT RUN",
            }
            active_field = None
            continue

        if current is None:
            continue

        m_field = FIELD_RE.match(raw_line)
        if m_field:
            key = m_field.group(1).strip().lower()
            val = m_field.group(2).strip()
            active_field = key
            if key == "requirement":
                current["requirement"] = val
            elif key == "affected files":
                items = [normalize_rel(x, repo_root) for x in val.split(",")]
                current["affected_files"] = [x for x in items if x]
            elif key == "maestro flow":
                current["flow"] = normalize_rel(val, repo_root)
            elif key == "precondition":
                current["precondition"] = val
            elif key == "steps":
                if val:
                    current["steps"].append(val)
            elif key == "expected":
                current["expected"] = val
            elif key == "actual":
                current["actual"] = val
            elif key == "status":
                current["status"] = val.upper()
            continue

        if active_field == "steps" and raw_line.strip():
            current["steps"].append(raw_line.strip())
        elif active_field == "affected files" and raw_line.strip().startswith("-"):
            item = normalize_rel(raw_line.strip().lstrip("-").strip(), repo_root)
            if item:
                current["affected_files"].append(item)

    if current:
        cases.append(current)
    return cases


def resolve_maestro_subflows(flow_rel: str, repo_root: Path) -> Set[str]:
    """Recursively resolves runFlow YAML dependencies relative to each flow file."""
    discovered: Set[str] = set()
    if not flow_rel:
        return discovered

    stack = [repo_root / flow_rel]
    visited: Set[Path] = set()

    while stack:
        cur = stack.pop().resolve()
        if cur in visited or not cur.is_file():
            continue
        visited.add(cur)
        try:
            text = cur.read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue

        for line in text.splitlines():
            m = RUN_FLOW_INLINE_RE.match(line) or RUN_FLOW_FILE_RE.match(line)
            if not m:
                continue
            ref = m.group(1).strip()
            target = (cur.parent / ref).resolve()
            if not target.is_file():
                target = (repo_root / ref).resolve()
            if target.is_file():
                try:
                    rel = target.relative_to(repo_root.resolve()).as_posix()
                except ValueError:
                    rel = target.as_posix()
                discovered.add(rel)
                stack.append(target)
    return discovered


def git_changed_files(last_commit: Optional[str], repo_root: Path) -> Set[str]:
    changed: Set[str] = set()
    if last_commit:
        res = subprocess.run(
            ["git", "diff", "--name-only", last_commit],
            cwd=repo_root,
            capture_output=True,
            text=True,
        )
        if res.returncode == 0:
            for line in res.stdout.splitlines():
                if line.strip():
                    changed.add(normalize_rel(line, repo_root))

    # Also capture untracked / modified files in working tree
    res_status = subprocess.run(
        ["git", "status", "--porcelain"],
        cwd=repo_root,
        capture_output=True,
        text=True,
    )
    if res_status.returncode == 0:
        for line in res_status.stdout.splitlines():
            if len(line) < 4:
                continue
            path_part = line[3:].strip()
            if " -> " in path_part:
                path_part = path_part.split(" -> ", 1)[1].strip()
            if path_part:
                changed.add(normalize_rel(path_part, repo_root))
    return changed


def collect_changed_files(
    state: dict, tracked_files: Set[str], repo_root: Path
) -> Set[str]:
    prev_hashes: Dict[str, str] = state.get("file_hashes") or {}
    changed: Set[str] = set()

    if prev_hashes:
        # Hash comparison works accurately even for uncommitted edits between runs
        all_candidates = set(prev_hashes.keys()) | tracked_files
        for rel in all_candidates:
            cur_hash = sha256_file(repo_root / rel)
            old_hash = prev_hashes.get(rel)
            if cur_hash != old_hash:
                changed.add(rel)
    else:
        changed |= git_changed_files(state.get("last_verified_commit"), repo_root)

    # Include any newly modified files reported by git diff since last_verified_commit
    # that were not yet in prev_hashes (e.g., newly added files in app/src)
    last_commit = state.get("last_verified_commit")
    if last_commit:
        for rel in git_changed_files(last_commit, repo_root):
            if rel not in prev_hashes:
                changed.add(rel)

    return changed


def analyze(feature: str, full: bool, repo_root: Path) -> dict:
    verify_dir = repo_root / ".agents" / "verify" / feature
    tc_path = verify_dir / "testcases.md"
    state_path = verify_dir / "state.json"

    cases = parse_testcases(tc_path, repo_root)
    state = {}
    if state_path.is_file():
        try:
            state = json.loads(state_path.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            state = {}

    is_first_run = not bool(state.get("last_verified_apk_sha256"))
    prev_tcs: Dict[str, dict] = state.get("testcases") or {}

    tracked_files: Set[str] = set()
    subflow_map: Dict[str, Set[str]] = {}
    for tc in cases:
        subflows = resolve_maestro_subflows(tc["flow"], repo_root)
        subflow_map[tc["id"]] = subflows
        tracked_files.update(tc["affected_files"])
        if tc["flow"]:
            tracked_files.add(tc["flow"])
        tracked_files.update(subflows)

    changed_files = set() if is_first_run else collect_changed_files(state, tracked_files, repo_root)
    # Filter changed_files to relevant project files (ignore .agents/verify/ itself)
    changed_files = {
        f for f in changed_files if not f.startswith(".agents/verify/")
    }

    decisions: List[dict] = []
    for tc in cases:
        tc_id = tc["id"]
        prev = prev_tcs.get(tc_id)
        prev_status = (prev or {}).get("status", "NOT RUN").upper()
        flow_set = ({tc["flow"]} if tc["flow"] else set()) | subflow_map[tc_id]
        affected_set = set(tc["affected_files"])

        if full:
            action = "RUN"
            reason = "full_requested"
            triggers: List[str] = []
        elif is_first_run or prev is None:
            action = "RUN"
            reason = "first_run"
            triggers = []
        else:
            flow_hits = sorted(changed_files & flow_set)
            code_hits = sorted(changed_files & affected_set)
            if flow_hits:
                action = "RUN"
                reason = "flow_changed"
                triggers = flow_hits
            elif code_hits:
                action = "RUN"
                reason = "affected_by_code_change"
                triggers = code_hits
            elif prev_status in ("FAIL", "BLOCKED", "NOT RUN"):
                action = "RUN"
                reason = f"previous_{prev_status.lower().replace(' ', '_')}"
                triggers = []
            else:
                action = "CARRY_OVER"
                reason = "unaffected_prev_pass"
                triggers = []

        decisions.append(
            {
                "id": tc_id,
                "title": tc["title"],
                "flow": tc["flow"],
                "action": action,
                "reason": reason,
                "triggers": triggers,
                "prev_status": prev_status,
                "prev_run_id": (prev or {}).get("last_run_id"),
            }
        )

    run_ids = [d["id"] for d in decisions if d["action"] == "RUN"]
    carry_ids = [d["id"] for d in decisions if d["action"] == "CARRY_OVER"]
    mode = "full" if (full or is_first_run or len(carry_ids) == 0) else "incremental"

    return {
        "feature": feature,
        "mode": mode,
        "is_first_run": is_first_run,
        "full_requested": full,
        "changed_files": sorted(changed_files),
        "run_count": len(run_ids),
        "carry_over_count": len(carry_ids),
        "run_ids": run_ids,
        "carry_over_ids": carry_ids,
        "decisions": decisions,
    }


def print_summary(result: dict) -> None:
    print(f"Feature: {result['feature']}")
    print(f"Mode: {result['mode'].upper()} (RUN: {result['run_count']}, CARRY_OVER: {result['carry_over_count']})")
    if result["changed_files"]:
        print("Changed files since last verify:")
        for f in result["changed_files"]:
            print(f"  - {f}")
    else:
        print("Changed files since last verify: (none / first run)")
    print("\nTest Case Impact Plan:")
    for d in result["decisions"]:
        trig = f" [{', '.join(d['triggers'])}]" if d["triggers"] else ""
        print(f"  - {d['id']} | {d['action']:<10} | {d['reason']}{trig} | flow={d['flow'] or 'NONE'}")


def main() -> int:
    parser = argparse.ArgumentParser(description="Select affected test cases for incremental verification.")
    parser.add_argument("--feature", required=True, help="Feature name under .agents/verify/<feature>")
    parser.add_argument("--full", action="store_true", help="Force running all test cases (only when explicitly requested)")
    parser.add_argument("--repo-root", default=".", help="Repository root path")
    parser.add_argument("--json", action="store_true", dest="as_json", help="Emit JSON output")
    args = parser.parse_args()

    result = analyze(args.feature, args.full, Path(args.repo_root).resolve())
    if args.as_json:
        print(json.dumps(result, indent=2, ensure_ascii=False))
    else:
        print_summary(result)
    return 0


if __name__ == "__main__":
    sys.exit(main())