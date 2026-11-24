#!/usr/bin/env python3
"""Merges run results into testcases.md & state.json and renders report.html.

- Preserves unaffected PASS test cases during incremental re-verification.
- Updates Actual & Status lines inside .agents/verify/<feature>/testcases.md.
- Embeds compressed actual screenshots (JPEG via macOS sips) + zoom lightbox.
- Includes inline HTML5 <video controls> reproduction video & highlighted filtered logs on FAIL.
"""

import argparse
import base64
import datetime
import html
import json
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Dict, List, Optional, Set

# Reuse parser & hashing helpers from sibling select-affected.py
SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))
import importlib.util

_spec = importlib.util.spec_from_file_location("select_affected", SCRIPT_DIR / "select-affected.py")
select_affected = importlib.util.module_from_spec(_spec)  # type: ignore
_spec.loader.exec_module(select_affected)  # type: ignore


TC_HEADING_RE = re.compile(r"^##\s+(TC-\d+)\s+(.*)$")


def current_git_commit(repo_root: Path) -> str:
    res = subprocess.run(
        ["git", "rev-parse", "--short", "HEAD"],
        cwd=repo_root,
        capture_output=True,
        text=True,
    )
    return res.stdout.strip() if res.returncode == 0 else "unknown"


def encode_image_data_uri(img_path: Path, tmp_dir: Path) -> Optional[str]:
    if not img_path.is_file():
        return None
    jpg_out = tmp_dir / f"{img_path.stem}_{abs(hash(str(img_path)))}.jpg"
    try:
        res = subprocess.run(
            ["sips", "-s", "format", "jpeg", "-s", "formatOptions", "72", "-Z", "1200", str(img_path), "--out", str(jpg_out)],
            capture_output=True,
        )
        if res.returncode == 0 and jpg_out.is_file() and jpg_out.stat().st_size > 0:
            b64 = base64.b64encode(jpg_out.read_bytes()).decode("ascii")
            return f"data:image/jpeg;base64,{b64}"
    except FileNotFoundError:
        pass
    b64 = base64.b64encode(img_path.read_bytes()).decode("ascii")
    return f"data:image/png;base64,{b64}"


def encode_video_src(video_path: Path, report_dir: Path, embed_video: bool) -> str:
    if embed_video:
        b64 = base64.b64encode(video_path.read_bytes()).decode("ascii")
        return f"data:video/mp4;base64,{b64}"
    return video_path.relative_to(report_dir).as_posix()


def update_testcases_md(tc_path: Path, merged_by_id: Dict[str, dict]) -> None:
    lines = tc_path.read_text(encoding="utf-8").splitlines()
    out: List[str] = []
    cur_id: Optional[str] = None
    seen_actual = False
    seen_status = False

    def flush_missing() -> None:
        nonlocal seen_actual, seen_status
        if cur_id and cur_id in merged_by_id:
            entry = merged_by_id[cur_id]
            if not seen_actual:
                out.append(f"- Actual: {entry['actual']}")
            if not seen_status:
                out.append(f"- Status: {entry['status']}")

    for line in lines:
        m = TC_HEADING_RE.match(line)
        if m:
            flush_missing()
            cur_id = m.group(1).strip()
            seen_actual = False
            seen_status = False
            out.append(line)
            continue

        if cur_id and cur_id in merged_by_id:
            if re.match(r"^-\s+Actual:", line, re.IGNORECASE):
                out.append(f"- Actual: {merged_by_id[cur_id]['actual']}")
                seen_actual = True
                continue
            if re.match(r"^-\s+Status:", line, re.IGNORECASE):
                out.append(f"- Status: {merged_by_id[cur_id]['status']}")
                seen_status = True
                continue

        out.append(line)

    flush_missing()
    # Respect EOF no-trailing-newline rule
    tc_path.write_text("\n".join(out), encoding="utf-8")


def highlight_log_html(log_text: str) -> str:
    rendered: List[str] = []
    for line in log_text.splitlines():
        esc = html.escape(line)
        if line.startswith("=== ") and line.endswith(" ==="):
            rendered.append(f'<span class="log-sec">{esc}</span>')
        elif (
            "FATAL EXCEPTION" in line
            or "AndroidRuntime" in line
            or " E/" in line
            or " F/" in line
            or "<-- HTTP FAILED" in line
            or re.search(r"<--\s+[45]\d\d\b", line)
            or line.startswith("Error:")
            or line.startswith("Failed Step")
        ):
            rendered.append(f'<span class="log-err">{esc}</span>')
        elif " W/" in line or line.startswith("Debug Hint:"):
            rendered.append(f'<span class="log-warn">{esc}</span>')
        elif "--> " in line or "<-- 200" in line:
            rendered.append(f'<span class="log-net">{esc}</span>')
        else:
            rendered.append(esc)
    return "\n".join(rendered)


CSS = """
:root{color-scheme:light;--bg:#f8fafc;--card:#ffffff;--text:#0f172a;--muted:#64748b;--border:#cbd5e1;
--pass-bg:#dcfce7;--pass-fg:#166534;--fail-bg:#fee2e2;--fail-fg:#991b1b;
--blk-bg:#fef3c7;--blk-fg:#92400e;--skip-bg:#e2e8f0;--skip-fg:#475569;--accent:#2563eb}
*{box-sizing:border-box}
body{margin:0;padding:24px;background:var(--bg);color:var(--text);font:13px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif}
h1{font-size:20px;margin:0 0 12px}
h2{font-size:15px;margin:20px 0 8px}
.header-card,.summary-bar,.table-wrap{background:var(--card);border:1px solid var(--border);border-radius:10px;padding:14px 16px;margin-bottom:14px}
.meta-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:8px 18px;font-size:12.5px}
.meta-item b{color:var(--muted);font-weight:600;margin-right:6px}
code{font:11.5px Menlo,Consolas,monospace;background:#f1f5f9;padding:1px 5px;border-radius:4px;word-break:break-all}
.summary-cards{display:flex;flex-wrap:wrap;gap:10px;align-items:center}
.stat{padding:8px 14px;border-radius:8px;border:1px solid var(--border);min-width:92px;text-align:center}
.stat .num{font-size:18px;font-weight:700;display:block}
.stat .lbl{font-size:11px;color:var(--muted);text-transform:uppercase}
.stat.PASS{background:var(--pass-bg);color:var(--pass-fg);border-color:#86efac}
.stat.FAIL{background:var(--fail-bg);color:var(--fail-fg);border-color:#fca5a5}
.stat.BLOCKED{background:var(--blk-bg);color:var(--blk-fg);border-color:#fcd34d}
.filters{margin-top:12px;display:flex;gap:8px;flex-wrap:wrap}
.fbtn{border:1px solid var(--border);background:#fff;padding:5px 12px;border-radius:999px;cursor:pointer;font-size:12px;font-weight:600;color:var(--text)}
.fbtn.active{background:var(--accent);color:#fff;border-color:var(--accent)}
.table-wrap{padding:0;overflow-x:auto}
table.cases{width:100%;min-width:1280px;border-collapse:collapse;table-layout:fixed}
table.cases th,table.cases td{border-bottom:1px solid var(--border);border-right:1px solid #e2e8f0;padding:8px 10px;text-align:left;vertical-align:top;word-wrap:break-word}
table.cases thead th{background:#eff6ff;position:sticky;top:0;z-index:2;font-weight:700;font-size:12px}
table.cases tr.hidden{display:none}
.badge{display:inline-block;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;white-space:nowrap}
.badge.PASS{background:var(--pass-bg);color:var(--pass-fg)}
.badge.FAIL{background:var(--fail-bg);color:var(--fail-fg)}
.badge.BLOCKED{background:var(--blk-bg);color:var(--blk-fg)}
.badge.NOTRUN,.badge.SKIPPED{background:var(--skip-bg);color:var(--skip-fg)}
.exec-tag{display:inline-block;margin-top:4px;padding:1px 6px;border-radius:4px;font-size:10.5px;font-weight:600}
.exec-rerun{background:#dbeafe;color:#1d4ed8}
.exec-cached{background:#f1f5f9;color:#475569}
.req-tag{display:block;font-size:11px;color:var(--muted);margin-top:3px}
ol.steps{margin:0;padding-left:18px}
ol.steps li{margin-bottom:2px}
.err-box{background:#fef2f2;border:1px solid #fecaca;border-radius:6px;padding:8px;margin-bottom:8px;font-size:12px;color:#7f1d1d}
.err-box .err-title{font-weight:700;margin-bottom:3px}
.shots{display:flex;flex-wrap:wrap;gap:6px;margin:6px 0}
.shots figure{margin:0;text-align:center}
.shots img{height:130px;border:1px solid var(--border);border-radius:6px;cursor:zoom-in;display:block}
.shots figcaption{font-size:10px;color:var(--muted);margin-top:2px;max-width:130px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.video-box{margin:8px 0}
.video-box video{width:100%;max-width:280px;max-height:260px;border-radius:6px;border:1px solid var(--border);background:#000;display:block}
.video-box a{font-size:11px;color:var(--accent);display:inline-block;margin-top:3px}
details.log-box{margin-top:8px;border:1px solid var(--border);border-radius:6px;background:#0f172a;color:#e2e8f0}
details.log-box summary{padding:6px 10px;cursor:pointer;font-size:11.5px;font-weight:600;background:#1e293b;color:#f8fafc;border-radius:6px 6px 0 0;display:flex;justify-content:space-between;align-items:center}
details.log-box pre{margin:0;padding:8px 10px;max-height:300px;overflow:auto;font:11px/1.4 Menlo,Consolas,monospace;white-space:pre-wrap;word-break:break-word}
.log-sec{color:#38bdf8;font-weight:700}
.log-err{color:#f87171;font-weight:600}
.log-warn{color:#fbbf24}
.log-net{color:#4ade80}
.raw-links{margin-top:5px;font-size:11px;color:var(--muted)}
.raw-links a{color:var(--accent);margin-right:8px}
.copy-btn{background:#334155;color:#f8fafc;border:none;border-radius:4px;padding:2px 8px;font-size:10.5px;cursor:pointer}
.copy-btn:hover{background:#475569}
#zoom{position:fixed;inset:0;display:none;align-items:center;justify-content:center;background:rgba(15,23,42,.85);z-index:999;cursor:zoom-out}
#zoom img{max-width:94vw;max-height:94vh;border-radius:8px;box-shadow:0 20px 50px rgba(0,0,0,.5)}
@media print{body{padding:0}.filters,.copy-btn,#zoom{display:none!important}.table-wrap{overflow:visible}table.cases{min-width:0}}
"""

JS = """
<div id="zoom" onclick="this.style.display='none'"><img alt="Zoomed screenshot"></div>
<script>
document.addEventListener('click', function(e) {
  var img = e.target.closest('.shots img');
  if (img) {
    var z = document.getElementById('zoom');
    z.firstChild.src = img.src;
    z.style.display = 'flex';
    return;
  }
  var btn = e.target.closest('.copy-btn');
  if (btn) {
    e.preventDefault();
    e.stopPropagation();
    var pre = btn.closest('details').querySelector('pre');
    if (pre && navigator.clipboard) {
      navigator.clipboard.writeText(pre.innerText).then(function() {
        var old = btn.textContent;
        btn.textContent = 'Copied!';
        setTimeout(function() { btn.textContent = old; }, 1200);
      });
    }
    return;
  }
  var fbtn = e.target.closest('.fbtn');
  if (fbtn) {
    document.querySelectorAll('.fbtn').forEach(function(b) { b.classList.remove('active'); });
    fbtn.classList.add('active');
    var mode = fbtn.dataset.filter;
    document.querySelectorAll('table.cases tbody tr').forEach(function(tr) {
      var st = tr.dataset.status;
      var ex = tr.dataset.exec;
      var show = (mode === 'ALL') || (mode === 'RERUN' && ex === 're-run') || (st === mode);
      tr.classList.toggle('hidden', !show);
    });
  }
});
</script>
"""


def format_steps_html(steps: List[str]) -> str:
    if not steps:
        return ""
    items = []
    for s in steps:
        cleaned = re.sub(r"^\d+\.\s*", "", s).strip()
        items.append(f"<li>{html.escape(cleaned)}</li>")
    return "<ol class='steps'>" + "".join(items) + "</ol>"


def render_report(
    feature: str,
    run_id: str,
    apk_sha256: str,
    device: str,
    plan_status: str,
    mode_override: Optional[str],
    embed_video: bool,
    repo_root: Path,
) -> Path:
    verify_dir = repo_root / ".agents" / "verify" / feature
    tc_path = verify_dir / "testcases.md"
    state_path = verify_dir / "state.json"
    run_base = verify_dir / "runs" / run_id

    cases = select_affected.parse_testcases(tc_path, repo_root)
    prev_state = {}
    if state_path.is_file():
        try:
            prev_state = json.loads(state_path.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            prev_state = {}

    prev_tcs: Dict[str, dict] = prev_state.get("testcases") or {}
    prev_apk = prev_state.get("last_verified_apk_sha256")
    git_commit = current_git_commit(repo_root)
    now_str = datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S")

    merged_rows: List[dict] = []
    merged_by_id: Dict[str, dict] = {}
    new_tc_state: Dict[str, dict] = {}
    tracked_files: Set[str] = set()

    rerun_count = 0
    cached_count = 0

    for tc in cases:
        tc_id = tc["id"]
        tc_run_dir = run_base / tc_id
        summary_file = tc_run_dir / "summary.json"
        subflows = select_affected.resolve_maestro_subflows(tc["flow"], repo_root)
        tracked_files.update(tc["affected_files"])
        if tc["flow"]:
            tracked_files.add(tc["flow"])
        tracked_files.update(subflows)

        if summary_file.is_file():
            summary = json.loads(summary_file.read_text(encoding="utf-8"))
            status = summary.get("status", "FAIL").upper()
            actual = summary.get("actual") or tc["actual"]
            duration_ms = summary.get("duration_ms", 0)
            rel_run_dir = tc_run_dir.relative_to(verify_dir).as_posix()
            execution = "re-run"
            last_tc_run_id = run_id
            rerun_count += 1
        elif tc_id in prev_tcs and (prev_tcs[tc_id].get("status") or "").upper() == "PASS":
            prev = prev_tcs[tc_id]
            status = "PASS"
            actual = prev.get("actual") or tc["actual"]
            duration_ms = prev.get("duration_ms", 0)
            rel_run_dir = prev.get("run_dir")
            last_tc_run_id = prev.get("last_run_id") or prev_state.get("last_run_id") or "previous"
            summary = None
            if rel_run_dir:
                prev_sum = verify_dir / rel_run_dir / "summary.json"
                if prev_sum.is_file():
                    summary = json.loads(prev_sum.read_text(encoding="utf-8"))
            execution = "cached"
            cached_count += 1
        else:
            status = tc["status"] or "NOT RUN"
            actual = tc["actual"] or "NOT RUN"
            duration_ms = 0
            rel_run_dir = None
            last_tc_run_id = None
            summary = None
            execution = "not-run"

        row = {
            **tc,
            "status": status,
            "actual": actual,
            "duration_ms": duration_ms,
            "run_dir": rel_run_dir,
            "last_run_id": last_tc_run_id,
            "execution": execution,
            "summary": summary,
        }
        merged_rows.append(row)
        merged_by_id[tc_id] = row
        new_tc_state[tc_id] = {
            "status": status,
            "actual": actual,
            "last_run_id": last_tc_run_id,
            "last_apk_sha256": apk_sha256 if execution == "re-run" else (prev_tcs.get(tc_id) or {}).get("last_apk_sha256"),
            "duration_ms": duration_ms,
            "run_dir": rel_run_dir,
            "affected_files": tc["affected_files"],
            "flow": tc["flow"],
        }

    # Compute current file hashes for incremental tracking on next verify
    file_hashes: Dict[str, str] = {}
    for rel in sorted(tracked_files):
        h = select_affected.sha256_file(repo_root / rel)
        if h:
            file_hashes[rel] = h

    run_mode = mode_override or ("incremental" if cached_count > 0 else "full")

    # 1. Update testcases.md
    update_testcases_md(tc_path, merged_by_id)

    # 2. Save state.json
    plan_candidate = repo_root / ".agents" / "artifact" / "planning" / f"{feature}.md"
    new_state = {
        "feature": feature,
        "last_run_id": run_id,
        "last_verified_at": now_str,
        "last_verified_apk_sha256": apk_sha256,
        "previous_verified_apk_sha256": prev_apk if prev_apk != apk_sha256 else prev_state.get("previous_verified_apk_sha256"),
        "last_verified_commit": git_commit,
        "device": device,
        "plan_path": f".agents/artifact/planning/{feature}.md" if plan_candidate.is_file() else None,
        "plan_status": plan_status,
        "last_run_mode": run_mode,
        "file_hashes": file_hashes,
        "testcases": new_tc_state,
    }
    state_path.write_text(json.dumps(new_state, indent=2, ensure_ascii=False), encoding="utf-8")

    # 3. Render HTML report
    counts = {"PASS": 0, "FAIL": 0, "BLOCKED": 0, "SKIPPED": 0, "NOT RUN": 0}
    for r in merged_rows:
        st = r["status"] if r["status"] in counts else "NOT RUN"
        counts[st] += 1
    total = len(merged_rows)
    executed = counts["PASS"] + counts["FAIL"]
    pass_rate = f"{round(100 * counts['PASS'] / executed)}%" if executed else "-"

    plan_badge_map = {
        "matched": "Matched Planning",
        "no-plan": "No Planning (Codebase-derived)",
        "overridden": "Planning Drift Overridden by User",
    }
    plan_label = plan_badge_map.get(plan_status, plan_status)

    with tempfile.TemporaryDirectory(prefix="avverify-report-") as tmp:
        tmp_dir = Path(tmp)
        rows_html: List[str] = []

        for r in merged_rows:
            st = r["status"]
            st_cls = st.replace(" ", "")
            exec_kind = r["execution"]
            if exec_kind == "re-run":
                exec_badge = f'<span class="exec-tag exec-rerun">Re-run ({r["duration_ms"] / 1000:.1f}s)</span>'
            elif exec_kind == "cached":
                exec_badge = f'<span class="exec-tag exec-cached">Cached PASS ({html.escape(str(r["last_run_id"]))})</span>'
            else:
                exec_badge = ""

            ev_parts: List[str] = []
            tc_run_abs = (verify_dir / r["run_dir"]) if r["run_dir"] else None
            summary = r.get("summary") or {}

            if st == "FAIL":
                err_msg = summary.get("error_message")
                dbg_msg = summary.get("debug_message")
                fs = summary.get("failed_step") or {}
                if err_msg or fs:
                    ev_parts.append(
                        "<div class='err-box'>"
                        f"<div class='err-title'>Maestro Failure — Step #{html.escape(str(fs.get('sequence', '?')))} "
                        f"({html.escape(str(fs.get('command', 'command')))})</div>"
                        f"<div>{html.escape(str(err_msg or 'Command failed'))}</div>"
                        + (f"<div style='margin-top:4px;color:#991b1b'>{html.escape(str(dbg_msg))}</div>" if dbg_msg else "")
                        + "</div>"
                    )

            # Screenshots
            if tc_run_abs and tc_run_abs.is_dir():
                shot_rels = summary.get("screenshots") or []
                shot_figs: List[str] = []
                for srel in shot_rels:
                    spath = tc_run_abs / srel
                    uri = encode_image_data_uri(spath, tmp_dir)
                    if uri:
                        cap = html.escape(spath.name)
                        shot_figs.append(
                            f"<figure><img loading='lazy' alt='{cap}' src='{uri}'><figcaption>{cap}</figcaption></figure>"
                        )
                if shot_figs:
                    ev_parts.append("<div class='shots'>" + "".join(shot_figs) + "</div>")

                # Bug repro video (especially on FAIL, or whenever repro.mp4 exists)
                vid_rel = summary.get("video")
                if vid_rel:
                    vpath = tc_run_abs / vid_rel
                    if vpath.is_file():
                        vsrc = encode_video_src(vpath, verify_dir, embed_video)
                        vlink = vpath.relative_to(verify_dir).as_posix()
                        ev_parts.append(
                            "<div class='video-box'>"
                            f"<video controls preload='metadata' src='{html.escape(vsrc)}'></video>"
                            f"<a href='{html.escape(vlink)}' target='_blank'>Open / Download repro.mp4</a>"
                            "</div>"
                        )

                # Filtered inspection log (expanded by default on FAIL, collapsed on PASS)
                flog_rel = summary.get("filtered_log")
                if flog_rel and (tc_run_abs / flog_rel).is_file():
                    flog_text = (tc_run_abs / flog_rel).read_text(encoding="utf-8", errors="replace")
                    line_count = len(flog_text.splitlines())
                    open_attr = " open" if st == "FAIL" else ""
                    crashes = summary.get("crash_count", 0)
                    http_errs = summary.get("http_error_count", 0)
                    meta_hint = f" ({line_count} lines"
                    if crashes:
                        meta_hint += f", {crashes} crash lines"
                    if http_errs:
                        meta_hint += f", {http_errs} HTTP errors"
                    meta_hint += ")"
                    ev_parts.append(
                        f"<details class='log-box'{open_attr}>"
                        f"<summary><span>Filtered Device Log{html.escape(meta_hint)}</span>"
                        "<button type='button' class='copy-btn'>Copy</button></summary>"
                        f"<pre>{highlight_log_html(flog_text)}</pre>"
                        "</details>"
                    )

                # Raw log links for deep inspection
                raw_links: List[str] = []
                if summary.get("raw_logcat"):
                    raw_path = (tc_run_abs / summary["raw_logcat"]).relative_to(verify_dir).as_posix()
                    raw_links.append(f"<a href='{html.escape(raw_path)}' target='_blank'>Raw device-logcat.txt</a>")
                if summary.get("raw_maestro_log"):
                    mlog_path = (tc_run_abs / summary["raw_maestro_log"]).relative_to(verify_dir).as_posix()
                    raw_links.append(f"<a href='{html.escape(mlog_path)}' target='_blank'>maestro.log</a>")
                if raw_links:
                    ev_parts.append("<div class='raw-links'>" + "".join(raw_links) + "</div>")

            evidence_html = "".join(ev_parts) if ev_parts else "<span style='color:#94a3b8'>—</span>"

            rows_html.append(
                f"<tr id='{html.escape(r['id'])}' data-status='{html.escape(st)}' data-exec='{html.escape(exec_kind)}'>"
                f"<td><b>{html.escape(r['id'])}</b>"
                + (f"<span class='req-tag'>{html.escape(r['requirement'])}</span>" if r["requirement"] else "")
                + f"{exec_badge}</td>"
                f"<td><b>{html.escape(r['title'])}</b>"
                + (f"<div class='req-tag'><code>{html.escape(r['flow'])}</code></div>" if r["flow"] else "")
                + "</td>"
                f"<td>{html.escape(r['precondition'])}</td>"
                f"<td>{format_steps_html(r['steps'])}</td>"
                f"<td>{html.escape(r['expected'])}</td>"
                f"<td>{html.escape(r['actual'])}</td>"
                f"<td style='text-align:center'><span class='badge {st_cls}'>{html.escape(st)}</span></td>"
                f"<td>{evidence_html}</td>"
                "</tr>"
            )

        prev_sha_disp = (new_state["previous_verified_apk_sha256"] or "None (First run)")[:16]
        cur_sha_disp = (apk_sha256 or "unknown")[:16]

        doc = f"""<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Verify Report — {html.escape(feature)}</title>
<style>{CSS}</style>
</head>
<body>
<h1>AV-Movie Verification Report: {html.escape(feature)}</h1>

<div class="header-card">
  <div class="meta-grid">
    <div class="meta-item"><b>Run ID:</b> <code>{html.escape(run_id)}</code></div>
    <div class="meta-item"><b>Generated:</b> {html.escape(now_str)}</div>
    <div class="meta-item"><b>Run Mode:</b> <code>{html.escape(run_mode.upper())}</code> (Re-run: {rerun_count}, Cached PASS: {cached_count})</div>
    <div class="meta-item"><b>Planning Check:</b> {html.escape(plan_label)}</div>
    <div class="meta-item"><b>Device:</b> {html.escape(device)}</div>
    <div class="meta-item"><b>Git Commit:</b> <code>{html.escape(git_commit)}</code></div>
    <div class="meta-item"><b>Current APK SHA-256:</b> <code>{html.escape(cur_sha_disp)}...</code></div>
    <div class="meta-item"><b>Previous Verified APK:</b> <code>{html.escape(prev_sha_disp)}</code></div>
  </div>
</div>

<div class="summary-bar">
  <div class="summary-cards">
    <div class="stat"><span class="num">{total}</span><span class="lbl">Total</span></div>
    <div class="stat PASS"><span class="num">{counts['PASS']}</span><span class="lbl">Pass</span></div>
    <div class="stat FAIL"><span class="num">{counts['FAIL']}</span><span class="lbl">Fail</span></div>
    <div class="stat BLOCKED"><span class="num">{counts['BLOCKED']}</span><span class="lbl">Blocked</span></div>
    <div class="stat"><span class="num">{pass_rate}</span><span class="lbl">Pass Rate</span></div>
    <div class="stat"><span class="num">{rerun_count} / {cached_count}</span><span class="lbl">Re-run / Cached</span></div>
  </div>
  <div class="filters">
    <button type="button" class="fbtn active" data-filter="ALL">All ({total})</button>
    <button type="button" class="fbtn" data-filter="FAIL">Fail ({counts['FAIL']})</button>
    <button type="button" class="fbtn" data-filter="PASS">Pass ({counts['PASS']})</button>
    <button type="button" class="fbtn" data-filter="RERUN">Re-run Only ({rerun_count})</button>
  </div>
</div>

<div class="table-wrap">
  <table class="cases">
    <colgroup>
      <col style="width:105px">
      <col style="width:14%">
      <col style="width:12%">
      <col style="width:15%">
      <col style="width:14%">
      <col style="width:15%">
      <col style="width:86px">
      <col style="width:340px">
    </colgroup>
    <thead>
      <tr>
        <th>ID / Scope</th>
        <th>Test Case</th>
        <th>Precondition</th>
        <th>Steps</th>
        <th>Expected</th>
        <th>Actual</th>
        <th>Status</th>
        <th>Evidence &amp; Inspection</th>
      </tr>
    </thead>
    <tbody>
      {"".join(rows_html)}
    </tbody>
  </table>
</div>
{JS}
</body>
</html>"""

        report_path = verify_dir / "report.html"
        report_path.write_text(doc, encoding="utf-8")
        return report_path


def main() -> int:
    parser = argparse.ArgumentParser(description="Update testcases.md, state.json, and render report.html.")
    parser.add_argument("--feature", required=True)
    parser.add_argument("--run-id", required=True)
    parser.add_argument("--apk-sha256", required=True)
    parser.add_argument("--device", default="Android device")
    parser.add_argument("--plan-status", default="matched", choices=["matched", "no-plan", "overridden"])
    parser.add_argument("--mode", choices=["full", "incremental"], default=None)
    parser.add_argument("--embed-video", action="store_true", help="Embed repro.mp4 as base64 in HTML")
    parser.add_argument("--repo-root", default=".")
    args = parser.parse_args()

    out = render_report(
        feature=args.feature,
        run_id=args.run_id,
        apk_sha256=args.apk_sha256,
        device=args.device,
        plan_status=args.plan_status,
        mode_override=args.mode,
        embed_video=args.embed_video,
        repo_root=Path(args.repo_root).resolve(),
    )
    print(out)
    return 0


if __name__ == "__main__":
    sys.exit(main())