#!/usr/bin/env python3
"""Merges run results into testcases.md & state.json and renders a QC-friendly report.html.

- Keeps testcases.md and report.html 100% readable for QC (no code file paths, no YAML paths,
  no programming jargon in test case descriptions).
- Preserves unaffected PASS test cases during incremental re-verification.
- Embeds compressed actual screenshots (JPEG via macOS sips) + zoom lightbox.
- Includes inline HTML5 <video controls> reproduction video and highlighted bug-inspection logs
  ONLY for FAIL test cases (hidden on PASS cases).
"""

import argparse
import base64
import datetime
import html
import importlib.util
import json
import re
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Dict, List, Optional, Set


SCRIPT_DIR = Path(__file__).resolve().parent
_spec = importlib.util.spec_from_file_location("select_affected", SCRIPT_DIR / "select-affected.py")
select_affected = importlib.util.module_from_spec(_spec)  # type: ignore
_spec.loader.exec_module(select_affected)  # type: ignore


TC_HEADING_RE = re.compile(r"^##\s+(TC-\d+)\s+(.*)$")
VI_MARKERS = ("đ", "ư", "ơ", "ă", "ạ", "ả", "ấ", "ầ", "ế", "ệ", "ộ", "ờ", "ứ", "ủ", "ị")


def detect_lang(tc_path: Path, override: Optional[str]) -> str:
    if override in ("vi", "en"):
        return override
    text = tc_path.read_text(encoding="utf-8", errors="replace").lower()
    return "vi" if any(ch in text for ch in VI_MARKERS) else "en"


def extract_doc_title(tc_path: Path, fallback: str) -> str:
    for line in tc_path.read_text(encoding="utf-8", errors="replace").splitlines():
        if line.startswith("# "):
            return line[2:].strip()
    return fallback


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


def update_testcases_md(tc_path: Path, merged_by_id: Dict[str, dict], lang: str) -> None:
    lines = tc_path.read_text(encoding="utf-8").splitlines()
    out: List[str] = []
    cur_id: Optional[str] = None
    seen_actual = False
    seen_status = False
    default_actual_label = "Kết quả thực tế" if lang == "vi" else "Actual"
    default_status_label = "Trạng thái" if lang == "vi" else "Status"

    def flush_missing() -> None:
        nonlocal seen_actual, seen_status
        if cur_id and cur_id in merged_by_id:
            entry = merged_by_id[cur_id]
            if not seen_actual:
                out.append(f"- {default_actual_label}: {entry['actual']}")
            if not seen_status:
                out.append(f"- {default_status_label}: {entry['status']}")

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
            m_act = re.match(r"^-\s+(Actual|Kết quả thực tế):", line, re.IGNORECASE)
            if m_act:
                out.append(f"- {m_act.group(1)}: {merged_by_id[cur_id]['actual']}")
                seen_actual = True
                continue
            m_st = re.match(r"^-\s+(Status|Trạng thái):", line, re.IGNORECASE)
            if m_st:
                out.append(f"- {m_st.group(1)}: {merged_by_id[cur_id]['status']}")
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
body{margin:0;padding:24px;background:var(--bg);color:var(--text);font:13.5px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif}
h1{font-size:20px;margin:0 0 12px}
.header-card,.summary-bar,.table-wrap{background:var(--card);border:1px solid var(--border);border-radius:10px;padding:14px 16px;margin-bottom:14px}
.meta-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:8px 18px;font-size:13px}
.meta-item b{color:var(--muted);font-weight:600;margin-right:6px}
code{font:11.5px Menlo,Consolas,monospace;background:#f1f5f9;padding:1px 5px;border-radius:4px;word-break:break-all}
.summary-cards{display:flex;flex-wrap:wrap;gap:10px;align-items:center}
.stat{padding:8px 14px;border-radius:8px;border:1px solid var(--border);min-width:96px;text-align:center}
.stat .num{font-size:18px;font-weight:700;display:block}
.stat .lbl{font-size:11px;color:var(--muted);text-transform:uppercase}
.stat.PASS{background:var(--pass-bg);color:var(--pass-fg);border-color:#86efac}
.stat.FAIL{background:var(--fail-bg);color:var(--fail-fg);border-color:#fca5a5}
.stat.BLOCKED{background:var(--blk-bg);color:var(--blk-fg);border-color:#fcd34d}
.filters{margin-top:12px;display:flex;gap:8px;flex-wrap:wrap}
.fbtn{border:1px solid var(--border);background:#fff;padding:5px 12px;border-radius:999px;cursor:pointer;font-size:12px;font-weight:600;color:var(--text)}
.fbtn.active{background:var(--accent);color:#fff;border-color:var(--accent)}
.table-wrap{padding:0;overflow-x:auto}
table.cases{width:100%;min-width:1240px;border-collapse:collapse;table-layout:fixed}
table.cases th,table.cases td{border-bottom:1px solid var(--border);border-right:1px solid #e2e8f0;padding:9px 10px;text-align:left;vertical-align:top;word-wrap:break-word}
table.cases thead th{background:#eff6ff;position:sticky;top:0;z-index:2;font-weight:700;font-size:12.5px}
table.cases tr.hidden{display:none}
.badge{display:inline-block;padding:3px 9px;border-radius:999px;font-size:11px;font-weight:700;white-space:nowrap}
.badge.PASS{background:var(--pass-bg);color:var(--pass-fg)}
.badge.FAIL{background:var(--fail-bg);color:var(--fail-fg)}
.badge.BLOCKED{background:var(--blk-bg);color:var(--blk-fg)}
.badge.NOTRUN,.badge.SKIPPED{background:var(--skip-bg);color:var(--skip-fg)}
.badge-sub{display:block;font-size:10.5px;color:var(--muted);margin-top:3px}
.exec-tag{display:inline-block;margin-top:5px;padding:2px 6px;border-radius:4px;font-size:10.5px;font-weight:600}
.exec-rerun{background:#dbeafe;color:#1d4ed8}
.exec-cached{background:#f1f5f9;color:#475569}
ol.steps{margin:0;padding-left:18px}
ol.steps li{margin-bottom:3px}
.shots{display:flex;flex-wrap:wrap;gap:6px;margin:4px 0}
.shots figure{margin:0;text-align:center}
.shots img{height:130px;border:1px solid var(--border);border-radius:6px;cursor:zoom-in;display:block}
.shots figcaption{font-size:10px;color:var(--muted);margin-top:2px;max-width:130px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.video-box{margin:8px 0}
.video-box video{width:100%;max-width:280px;max-height:260px;border-radius:6px;border:1px solid var(--border);background:#000;display:block}
.video-box a{font-size:11.5px;color:var(--accent);display:inline-block;margin-top:4px}
details.log-box{margin-top:8px;border:1px solid var(--border);border-radius:6px;background:#0f172a;color:#e2e8f0}
details.log-box summary{padding:6px 10px;cursor:pointer;font-size:11.5px;font-weight:600;background:#1e293b;color:#f8fafc;border-radius:6px 6px 0 0;display:flex;justify-content:space-between;align-items:center}
details.log-box pre{margin:0;padding:8px 10px;max-height:300px;overflow:auto;font:11px/1.4 Menlo,Consolas,monospace;white-space:pre-wrap;word-break:break-word}
.log-sec{color:#38bdf8;font-weight:700}
.log-err{color:#f87171;font-weight:600}
.log-warn{color:#fbbf24}
.log-net{color:#4ade80}
.raw-links{margin-top:6px;font-size:11px;color:var(--muted)}
.raw-links a{color:var(--accent);margin-right:10px}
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
    lang_override: Optional[str],
    repo_root: Path,
) -> Path:
    verify_dir = repo_root / ".agents" / "verify" / feature
    tc_path = verify_dir / "testcases.md"
    state_path = verify_dir / "state.json"
    run_base = verify_dir / "runs" / run_id

    lang = detect_lang(tc_path, lang_override)
    t = (lambda vi, en: vi) if lang == "vi" else (lambda vi, en: en)

    cases = select_affected.parse_testcases(tc_path, repo_root)
    doc_title = extract_doc_title(tc_path, feature)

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
            actual = tc["actual"] or t("Chưa chạy", "NOT RUN")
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

    file_hashes: Dict[str, str] = {}
    for rel in sorted(tracked_files):
        h = select_affected.sha256_file(repo_root / rel)
        if h:
            file_hashes[rel] = h

    run_mode = mode_override or ("incremental" if cached_count > 0 else "full")

    # 1. Update QC testcases.md
    update_testcases_md(tc_path, merged_by_id, lang)

    # 2. Save dev state.json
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

    # 3. Render QC-friendly HTML report
    counts = {"PASS": 0, "FAIL": 0, "BLOCKED": 0, "SKIPPED": 0, "NOT RUN": 0}
    for r in merged_rows:
        st = r["status"] if r["status"] in counts else "NOT RUN"
        counts[st] += 1
    total = len(merged_rows)
    executed = counts["PASS"] + counts["FAIL"]
    pass_rate = f"{round(100 * counts['PASS'] / executed)}%" if executed else "-"

    status_vi = {
        "PASS": "Đạt",
        "FAIL": "Không đạt",
        "BLOCKED": "Chưa test được",
        "SKIPPED": "Bỏ qua",
        "NOT RUN": "Chưa chạy",
    }
    plan_labels = {
        "matched": t("Khớp với đặc tả tính năng", "Matches feature specification"),
        "no-plan": t("Không có tài liệu đặc tả trước đó", "No prior specification"),
        "overridden": t("Đã xác nhận chạy dù có khác biệt", "Difference acknowledged by user"),
    }
    plan_label = plan_labels.get(plan_status, plan_status)
    mode_label = (
        t(f"Chạy lại phần bị ảnh hưởng ({rerun_count} chạy mới, {cached_count} giữ kết quả đạt trước đó)",
          f"Incremental ({rerun_count} re-run, {cached_count} cached PASS)")
        if run_mode == "incremental"
        else t(f"Chạy đầy đủ ({rerun_count} test case)", f"Full run ({rerun_count} test cases)")
    )

    with tempfile.TemporaryDirectory(prefix="avverify-report-") as tmp:
        tmp_dir = Path(tmp)
        rows_html: List[str] = []

        for r in merged_rows:
            st = r["status"]
            st_cls = st.replace(" ", "")
            exec_kind = r["execution"]
            if exec_kind == "re-run":
                exec_badge = f'<span class="exec-tag exec-rerun">{t("Vừa chạy", "Ran now")} ({r["duration_ms"] / 1000:.1f}s)</span>'
            elif exec_kind == "cached":
                exec_badge = f'<span class="exec-tag exec-cached">{t("Giữ kết quả đạt", "Cached PASS")}</span>'
            else:
                exec_badge = ""

            ev_parts: List[str] = []
            tc_run_abs = (verify_dir / r["run_dir"]) if r["run_dir"] else None
            summary = r.get("summary") or {}

            if tc_run_abs and tc_run_abs.is_dir():
                # Screenshots (on PASS keep actual.png; on FAIL include all failure + actual screenshots)
                shot_rels = summary.get("screenshots") or []
                if st == "PASS" and "actual.png" in shot_rels:
                    shot_rels = ["actual.png"]
                shot_figs: List[str] = []
                for idx_s, srel in enumerate(shot_rels, start=1):
                    spath = tc_run_abs / srel
                    uri = encode_image_data_uri(spath, tmp_dir)
                    if uri:
                        cap = (
                            t("Ảnh màn hình thực tế", "Actual screenshot")
                            if spath.name == "actual.png"
                            else t(f"Ảnh thời điểm lỗi #{idx_s}", f"Failure screenshot #{idx_s}")
                        )
                        shot_figs.append(
                            f"<figure><img loading='lazy' alt='{html.escape(cap)}' src='{uri}'><figcaption>{html.escape(cap)}</figcaption></figure>"
                        )
                if shot_figs:
                    ev_parts.append("<div class='shots'>" + "".join(shot_figs) + "</div>")

                # Bug repro video & technical inspection logs ONLY on FAIL
                if st == "FAIL":
                    vid_rel = summary.get("video")
                    if vid_rel:
                        vpath = tc_run_abs / vid_rel
                        if vpath.is_file():
                            vsrc = encode_video_src(vpath, verify_dir, embed_video)
                            vlink = vpath.relative_to(verify_dir).as_posix()
                            ev_parts.append(
                                "<div class='video-box'>"
                                f"<video controls preload='metadata' src='{html.escape(vsrc)}'></video>"
                                f"<a href='{html.escape(vlink)}' target='_blank'>{t('Mở / Tải video tái hiện lỗi', 'Open / Download bug repro video')}</a>"
                                "</div>"
                            )

                    flog_rel = summary.get("filtered_log")
                    if flog_rel and (tc_run_abs / flog_rel).is_file():
                        flog_text = (tc_run_abs / flog_rel).read_text(encoding="utf-8", errors="replace")
                        line_count = len(flog_text.splitlines())
                        crashes = summary.get("crash_count", 0)
                        http_errs = summary.get("http_error_count", 0)
                        meta_hint = f" ({line_count} {t('dòng', 'lines')}"
                        if crashes:
                            meta_hint += f", {crashes} {t('dòng crash', 'crash lines')}"
                        if http_errs:
                            meta_hint += f", {http_errs} {t('lỗi mạng', 'HTTP errors')}"
                        meta_hint += ")"
                        ev_parts.append(
                            "<details class='log-box' open>"
                            f"<summary><span>{t('Log kiểm tra lỗi', 'Bug Inspection Log')}{html.escape(meta_hint)}</span>"
                            "<button type='button' class='copy-btn'>Copy</button></summary>"
                            f"<pre>{highlight_log_html(flog_text)}</pre>"
                            "</details>"
                        )

                    raw_links: List[str] = []
                    if summary.get("raw_logcat"):
                        raw_path = (tc_run_abs / summary["raw_logcat"]).relative_to(verify_dir).as_posix()
                        raw_links.append(f"<a href='{html.escape(raw_path)}' target='_blank'>{t('Xem log thiết bị đầy đủ', 'Raw device log')}</a>")
                    if summary.get("raw_maestro_log"):
                        mlog_path = (tc_run_abs / summary["raw_maestro_log"]).relative_to(verify_dir).as_posix()
                        raw_links.append(f"<a href='{html.escape(mlog_path)}' target='_blank'>{t('Xem nhật ký chạy test', 'Raw runner log')}</a>")
                    if raw_links:
                        ev_parts.append("<div class='raw-links'>" + "".join(raw_links) + "</div>")

            evidence_html = "".join(ev_parts) if ev_parts else "<span style='color:#94a3b8'>—</span>"
            st_sub = f"<span class='badge-sub'>{status_vi.get(st, '')}</span>" if lang == "vi" else ""

            rows_html.append(
                f"<tr id='{html.escape(r['id'])}' data-status='{html.escape(st)}' data-exec='{html.escape(exec_kind)}'>"
                f"<td><b>{html.escape(r['id'])}</b><div>{exec_badge}</div></td>"
                f"<td><b>{html.escape(r['title'])}</b></td>"
                f"<td>{html.escape(r['precondition'])}</td>"
                f"<td>{format_steps_html(r['steps'])}</td>"
                f"<td>{html.escape(r['expected'])}</td>"
                f"<td>{html.escape(r['actual'])}</td>"
                f"<td style='text-align:center'><span class='badge {st_cls}'>{html.escape(st)}</span>{st_sub}</td>"
                f"<td>{evidence_html}</td>"
                "</tr>"
            )

        cur_sha_disp = (apk_sha256 or "unknown")[:12]
        prev_sha_disp = (
            new_state["previous_verified_apk_sha256"][:12]
            if new_state["previous_verified_apk_sha256"]
            else t("Chưa có (Lần đầu)", "None (First run)")
        )

        doc = f"""<!doctype html>
<html lang="{lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{t('Báo cáo kiểm thử', 'Verification Report')} — {html.escape(doc_title)}</title>
<style>{CSS}</style>
</head>
<body>
<h1>{t('Báo cáo kiểm thử', 'Verification Report')}: {html.escape(doc_title)}</h1>

<div class="header-card">
  <div class="meta-grid">
    <div class="meta-item"><b>{t('Thiết bị', 'Device')}:</b> {html.escape(device)}</div>
    <div class="meta-item"><b>{t('Thời gian kiểm thử', 'Tested at')}:</b> {html.escape(now_str)}</div>
    <div class="meta-item"><b>{t('Phạm vi kiểm thử', 'Scope')}:</b> {html.escape(mode_label)}</div>
    <div class="meta-item"><b>{t('Đối chiếu đặc tả', 'Spec Check')}:</b> {html.escape(plan_label)}</div>
    <div class="meta-item"><b>{t('Mã bản cài đặt', 'Build ID')}:</b> <code>{html.escape(cur_sha_disp)}</code></div>
    <div class="meta-item"><b>{t('Bản kiểm thử trước', 'Previous Build')}:</b> <code>{html.escape(prev_sha_disp)}</code></div>
  </div>
</div>

<div class="summary-bar">
  <div class="summary-cards">
    <div class="stat"><span class="num">{total}</span><span class="lbl">{t('Tổng số', 'Total')}</span></div>
    <div class="stat PASS"><span class="num">{counts['PASS']}</span><span class="lbl">{t('Đạt (Pass)', 'Pass')}</span></div>
    <div class="stat FAIL"><span class="num">{counts['FAIL']}</span><span class="lbl">{t('Không đạt (Fail)', 'Fail')}</span></div>
    <div class="stat BLOCKED"><span class="num">{counts['BLOCKED']}</span><span class="lbl">{t('Chưa test được', 'Blocked')}</span></div>
    <div class="stat"><span class="num">{pass_rate}</span><span class="lbl">{t('Tỉ lệ đạt', 'Pass Rate')}</span></div>
  </div>
  <div class="filters">
    <button type="button" class="fbtn active" data-filter="ALL">{t('Tất cả', 'All')} ({total})</button>
    <button type="button" class="fbtn" data-filter="FAIL">{t('Không đạt', 'Fail')} ({counts['FAIL']})</button>
    <button type="button" class="fbtn" data-filter="PASS">{t('Đạt', 'Pass')} ({counts['PASS']})</button>
    <button type="button" class="fbtn" data-filter="RERUN">{t('Vừa chạy lại', 'Re-run Only')} ({rerun_count})</button>
  </div>
</div>

<div class="table-wrap">
  <table class="cases">
    <colgroup>
      <col style="width:105px">
      <col style="width:14%">
      <col style="width:12%">
      <col style="width:16%">
      <col style="width:15%">
      <col style="width:15%">
      <col style="width:88px">
      <col style="width:330px">
    </colgroup>
    <thead>
      <tr>
        <th>ID</th>
        <th>{t('Tên test case', 'Test Case')}</th>
        <th>{t('Điều kiện', 'Precondition')}</th>
        <th>{t('Các bước', 'Steps')}</th>
        <th>{t('Kết quả mong đợi', 'Expected')}</th>
        <th>{t('Kết quả thực tế', 'Actual')}</th>
        <th>{t('Trạng thái', 'Status')}</th>
        <th>{t('Bằng chứng', 'Evidence')}</th>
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
    parser = argparse.ArgumentParser(description="Update QC testcases.md, dev state.json, and render QC report.html.")
    parser.add_argument("--feature", required=True)
    parser.add_argument("--run-id", required=True)
    parser.add_argument("--apk-sha256", required=True)
    parser.add_argument("--device", default="Android device")
    parser.add_argument("--plan-status", default="matched", choices=["matched", "no-plan", "overridden"])
    parser.add_argument("--mode", choices=["full", "incremental"], default=None)
    parser.add_argument("--lang", choices=["vi", "en"], default=None)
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
        lang_override=args.lang,
        repo_root=Path(args.repo_root).resolve(),
    )
    print(out)
    return 0


if __name__ == "__main__":
    sys.exit(main())