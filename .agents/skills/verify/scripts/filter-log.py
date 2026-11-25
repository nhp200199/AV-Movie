#!/usr/bin/env python3
"""Extracts high-signal bug-inspection logs and QC-friendly summary from Maestro test outputs.

Reads Maestro's commands.json, logs/maestro.log, and logs/device-logcat.txt inside a TC run
directory, filters out Android framework noise and verbose HTTP headers/200 payloads, and
writes filtered.log + summary.json.
"""

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any, Dict, List, Optional, Set


LOGCAT_LINE_RE = re.compile(
    r"^(?P<ts>\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+)\s+(?P<level>[VDIWEF])/(?P<tag>[^(\s]+)\s*\(\s*(?P<pid>\d+)\):\s*(?P<msg>.*)$"
)
START_PROC_RE = re.compile(r"Start proc (\d+):([^\s/:]+)")
KILLING_PROC_RE = re.compile(r"Killing (\d+):([^\s/:]+)")

NOISY_TAGS = {
    "HWUI",
    "OpenGLRenderer",
    "Choreographer",
    "InsetsController",
    "InsetsSourceConsumer",
    "InputMethodManager",
    "ViewRootImpl",
    "ProfileInstaller",
    "libEGL",
    "AdrenoGLES",
    "AdrenoGLES-0",
    "GraphicBuffer",
    "BufferQueue",
    "SurfaceControl",
    "BLASTBufferQueue",
    "CompatChangeReporter",
    "ResourcesManager",
    "ActivityThread",
    "WindowOnBackDispatcher",
    "ImeTracker",
    "AutofillManager",
    "RenderInspector",
    "libc",
    "art",
    "nativeloader",
    "ziparchive",
    "gralloc4",
    "mali",
    "vulkan",
    "InteractionJankMonitor",
    "ScrollIdentify",
    "DesktopMode",
    "TrafficStats",
    "NetworkSecurityConfig",
    "AppCompat",
    "InsetsSourceProvider",
    "DisplayEventReceiver",
    "VRI",
    "InputTransport",
    "DecorView",
    "OplusActivityManager",
}

APP_TAG_HINTS = (
    "PhucNguyen",
    "MovieDetail",
    "AVMovie",
    "HomeScreen",
    "ExploreScreen",
    "CategoryDetail",
    "ArchiveScreen",
    "TAG",
    "Retrofit",
    "Coil",
    "Hilt",
)

OKHTTP_NOISY_HEADER_PREFIXES = (
    "content-type:",
    "content-length:",
    "date:",
    "etag:",
    "x-task-id:",
    "server:",
    "x-gateway-cache-status:",
    "cache-control:",
    "x-az:",
    "x-cache:",
    "via:",
    "x-amz-",
    "alt-svc:",
    "age:",
    "vary:",
    "access-control-",
    "strict-transport-security:",
    "x-frame-options:",
    "x-content-type-options:",
    "connection:",
    "keep-alive:",
)


def find_first(base: Path, name: str) -> Optional[Path]:
    if not base.exists():
        return None
    matches = sorted(base.rglob(name))
    return matches[0] if matches else None


def find_all_screenshots(tc_dir: Path) -> List[str]:
    found: List[Path] = []
    maestro_out = tc_dir / "maestro-output"
    if maestro_out.exists():
        found.extend(sorted(maestro_out.rglob("*.png")))
    actual = tc_dir / "actual.png"
    if actual.is_file():
        found.append(actual)

    unique: List[str] = []
    seen: Set[Path] = set()
    for p in found:
        rp = p.resolve()
        if rp not in seen:
            seen.add(rp)
            unique.append(p.relative_to(tc_dir).as_posix())
    return unique


def summarize_command_obj(cmd_obj: dict) -> str:
    if not isinstance(cmd_obj, dict) or not cmd_obj:
        return "unknownCommand"
    key = next(iter(cmd_obj.keys()))
    body = cmd_obj.get(key)
    if not isinstance(body, dict):
        return key
    if key == "assertConditionCommand":
        cond = body.get("condition") or {}
        if isinstance(cond, dict) and cond:
            ckey = next(iter(cond.keys()))
            cval = cond.get(ckey)
            if isinstance(cval, dict):
                target = cval.get("idRegex") or cval.get("textRegex") or json.dumps(cval)
                return f"assert({ckey}: {target})"
    if key == "tapOnElement":
        sel = body.get("selector") or {}
        target = sel.get("idRegex") or sel.get("textRegex") or ""
        return f"tapOn({target})"
    if key == "launchAppCommand":
        return f"launchApp({body.get('appId', '')})"
    if key == "runFlowCommand":
        return "runFlow"
    return key


def parse_commands_json(cmd_path: Optional[Path]) -> Dict[str, Any]:
    info: Dict[str, Any] = {
        "total_steps": 0,
        "completed_steps": 0,
        "failed_step": None,
        "error_message": None,
        "debug_message": None,
        "error_artifacts": [],
    }
    if not cmd_path or not cmd_path.is_file():
        return info

    try:
        entries = json.loads(cmd_path.read_text(encoding="utf-8", errors="replace"))
    except Exception:
        return info
    if not isinstance(entries, list):
        return info

    info["total_steps"] = len(entries)
    failed_entries: List[dict] = []
    for entry in entries:
        meta = entry.get("metadata") or {}
        st = meta.get("status")
        if st == "COMPLETED":
            info["completed_steps"] += 1
        elif st == "FAILED":
            failed_entries.append(entry)

    if failed_entries:
        root_fail = max(
            failed_entries,
            key=lambda e: (
                (e.get("metadata") or {}).get("depth", 0),
                (e.get("metadata") or {}).get("sequenceNumber", 0),
            ),
        )
        meta = root_fail.get("metadata") or {}
        err = meta.get("error") or {}
        info["failed_step"] = {
            "sequence": meta.get("sequenceNumber"),
            "depth": meta.get("depth"),
            "duration_ms": meta.get("duration"),
            "command": summarize_command_obj(root_fail.get("command") or {}),
        }
        info["error_message"] = err.get("message")
        info["debug_message"] = err.get("debugMessage")
        info["error_artifacts"] = [
            a.get("path") for a in (meta.get("artifacts") or []) if a.get("path")
        ]
    return info


def extract_maestro_log_errors(maestro_log: Optional[Path]) -> List[str]:
    if not maestro_log or not maestro_log.is_file():
        return []
    lines = maestro_log.read_text(encoding="utf-8", errors="replace").splitlines()
    err_indices = [
        i for i, l in enumerate(lines) if "[ERROR]" in l or "FAILED" in l
    ]
    if not err_indices:
        return []
    keep: Set[int] = set()
    for idx in err_indices:
        for j in range(max(0, idx - 6), min(len(lines), idx + 3)):
            keep.add(j)
    return [lines[i] for i in sorted(keep)]


def filter_device_logcat(
    logcat_path: Optional[Path], package_name: str, max_app_lines: int = 250
) -> Dict[str, List[str]]:
    sections: Dict[str, List[str]] = {
        "crashes": [],
        "network": [],
        "app": [],
        "lifecycle": [],
    }
    if not logcat_path or not logcat_path.is_file():
        return sections

    raw_lines = logcat_path.read_text(encoding="utf-8", errors="replace").splitlines()

    app_pids: Set[str] = set()
    for line in raw_lines:
        m = START_PROC_RE.search(line)
        if m and m.group(2) == package_name:
            app_pids.add(m.group(1))
        m2 = KILLING_PROC_RE.search(line)
        if m2 and m2.group(2) == package_name:
            app_pids.add(m2.group(1))

    in_crash_block = False
    crash_pid: Optional[str] = None
    in_http_error_body = False
    http_error_body_lines = 0

    for line in raw_lines:
        m = LOGCAT_LINE_RE.match(line)
        if not m:
            if in_crash_block and (
                line.startswith("\t") or "Caused by:" in line or "Exception" in line
            ):
                sections["crashes"].append(line)
            continue

        level = m.group("level")
        tag = m.group("tag")
        pid = m.group("pid")
        msg = m.group("msg")

        if package_name in msg and any(
            kw in msg
            for kw in (
                "Start proc",
                "Displayed ",
                "Force stopping",
                "Killing ",
                "WIN DEATH",
                "ANR in ",
            )
        ):
            sections["lifecycle"].append(line)

        # Only treat real errors/crashes as crashes (skip harmless D/I AndroidRuntime monkey launcher lines)
        is_crash_trigger = (
            (tag == "AndroidRuntime" and level in ("E", "F"))
            or "FATAL EXCEPTION" in msg
            or f"ANR in {package_name}" in msg
            or (tag == "System.err" and (pid in app_pids or package_name in msg))
        )
        if is_crash_trigger:
            in_crash_block = True
            crash_pid = pid
            sections["crashes"].append(line)
            continue

        if in_crash_block:
            if pid == crash_pid and (
                level in ("E", "F")
                or msg.lstrip().startswith("at ")
                or "Caused by:" in msg
                or "Exception" in msg
            ):
                sections["crashes"].append(line)
                continue
            else:
                in_crash_block = False
                crash_pid = None

        if app_pids and pid not in app_pids:
            continue

        if "okhttp" in tag.lower():
            if msg.startswith("--> ") and not msg.startswith("--> END"):
                sections["network"].append(line)
                in_http_error_body = False
                http_error_body_lines = 0
            elif msg.startswith("<-- HTTP FAILED"):
                sections["network"].append(line)
                in_http_error_body = False
            elif msg.startswith("<-- END HTTP"):
                in_http_error_body = False
                http_error_body_lines = 0
            elif msg.startswith("<-- "):
                sections["network"].append(line)
                m_code = re.match(r"^<--\s+(\d{3})\b", msg)
                if m_code and int(m_code.group(1)) >= 400:
                    in_http_error_body = True
                    http_error_body_lines = 0
                else:
                    in_http_error_body = False
            elif in_http_error_body:
                lower_msg = msg.lower().strip()
                if not lower_msg.startswith(OKHTTP_NOISY_HEADER_PREFIXES):
                    if http_error_body_lines < 25:
                        sections["network"].append(line)
                        http_error_body_lines += 1
            continue

        if tag in NOISY_TAGS or any(tag.startswith(p) for p in ("VRI[", "BLAST", "Oplus")):
            continue

        is_app_tag = any(h.lower() in tag.lower() for h in APP_TAG_HINTS)
        if level in ("E", "W", "F") or is_app_tag:
            if len(sections["app"]) < max_app_lines:
                sections["app"].append(line)

    return sections


def build_filtered_log_text(
    tc_id: str,
    status: str,
    flow: str,
    duration_ms: int,
    cmd_info: Dict[str, Any],
    maestro_errors: List[str],
    log_sections: Dict[str, List[str]],
) -> str:
    out: List[str] = []
    out.append(f"=== TEST CASE: {tc_id} ({status}) | {duration_ms / 1000:.2f}s | {flow} ===")

    if status != "PASS":
        out.append("")
        out.append("=== MAESTRO FAILURE ===")
        if cmd_info.get("failed_step"):
            fs = cmd_info["failed_step"]
            out.append(
                f"Failed Step #{fs.get('sequence')}: {fs.get('command')} "
                f"(duration: {fs.get('duration_ms')}ms)"
            )
        if cmd_info.get("error_message"):
            out.append(f"Error: {cmd_info['error_message']}")
        if cmd_info.get("debug_message"):
            out.append(f"Debug Hint: {cmd_info['debug_message']}")
        if maestro_errors:
            out.append("--- maestro.log excerpt ---")
            out.extend(maestro_errors)

    if log_sections["crashes"]:
        out.append("")
        out.append(f"=== CRASHES / EXCEPTIONS / ANR ({len(log_sections['crashes'])} lines) ===")
        out.extend(log_sections["crashes"])

    if log_sections["network"]:
        out.append("")
        out.append(f"=== NETWORK SUMMARY (OkHttp, {len(log_sections['network'])} lines) ===")
        out.extend(log_sections["network"])

    if log_sections["app"]:
        out.append("")
        out.append(f"=== APP LOGS (com.av.movie, {len(log_sections['app'])} lines) ===")
        out.extend(log_sections["app"])

    if log_sections["lifecycle"]:
        out.append("")
        out.append(f"=== APP LIFECYCLE ({len(log_sections['lifecycle'])} lines) ===")
        out.extend(log_sections["lifecycle"])

    return "\n".join(out)


def build_qc_actual_text(
    status: str, duration_ms: int, crash_count: int, http_errors: int, lang: str
) -> str:
    dur_s = f"{duration_ms / 1000:.1f}"
    if status == "PASS":
        if lang == "en":
            return f"Passed — all verification steps displayed as expected ({dur_s}s)."
        return f"Đạt — toàn bộ các bước kiểm tra đều hiển thị đúng như mong đợi ({dur_s} giây)."

    if lang == "en":
        if crash_count > 0:
            return f"Failed — application crashed or stopped unexpectedly ({dur_s}s). See screenshots, video, and error log."
        if http_errors > 0:
            return f"Failed — data loading failed during test ({dur_s}s). See screenshots, video, and error log."
        return f"Failed — expected screen or UI element did not appear after interaction ({dur_s}s). See screenshots, video, and error log."

    if crash_count > 0:
        return f"Không đạt — ứng dụng bị đóng đột ngột trong lúc kiểm tra ({dur_s} giây). Xem ảnh thực tế, video và log kiểm tra lỗi."
    if http_errors > 0:
        return f"Không đạt — tải dữ liệu gặp sự cố trong lúc kiểm tra ({dur_s} giây). Xem ảnh thực tế, video và log kiểm tra lỗi."
    return f"Không đạt — màn hình hoặc thành phần mong đợi không hiển thị đúng sau khi thao tác ({dur_s} giây). Xem ảnh thực tế, video và log kiểm tra lỗi."


def main() -> int:
    parser = argparse.ArgumentParser(description="Filter Maestro logs and write QC-friendly TC summary.json.")
    parser.add_argument("--tc-dir", required=True, help="Path to runs/<run-id>/<TC-NNN>")
    parser.add_argument("--tc-id", required=True, help="Test case ID, e.g. TC-001")
    parser.add_argument("--flow", required=True, help="Maestro flow file path")
    parser.add_argument("--status", required=True, choices=["PASS", "FAIL", "BLOCKED", "SKIPPED"])
    parser.add_argument("--duration-ms", type=int, default=0)
    parser.add_argument("--package", default="com.av.movie")
    parser.add_argument("--lang", default="vi", choices=["vi", "en"])
    args = parser.parse_args()

    tc_dir = Path(args.tc_dir)
    maestro_out = tc_dir / "maestro-output"

    cmd_path = find_first(maestro_out, "commands.json")
    logcat_path = find_first(maestro_out, "device-logcat.txt")
    maestro_log_path = find_first(maestro_out, "maestro.log")

    cmd_info = parse_commands_json(cmd_path)
    maestro_errors = extract_maestro_log_errors(maestro_log_path) if args.status != "PASS" else []
    log_sections = filter_device_logcat(logcat_path, args.package)

    filtered_text = build_filtered_log_text(
        tc_id=args.tc_id,
        status=args.status,
        flow=args.flow,
        duration_ms=args.duration_ms,
        cmd_info=cmd_info,
        maestro_errors=maestro_errors,
        log_sections=log_sections,
    )
    filtered_log_path = tc_dir / "filtered.log"
    filtered_log_path.write_text(filtered_text, encoding="utf-8")

    http_errors = sum(
        1
        for l in log_sections["network"]
        if "<-- HTTP FAILED" in l or re.search(r"<--\s+[45]\d\d\b", l)
    )
    crash_count = len(log_sections["crashes"])

    actual = build_qc_actual_text(
        status=args.status,
        duration_ms=args.duration_ms,
        crash_count=crash_count,
        http_errors=http_errors,
        lang=args.lang,
    )

    screenshots = find_all_screenshots(tc_dir)
    video_rel = "repro.mp4" if (tc_dir / "repro.mp4").is_file() else None

    summary = {
        "tc_id": args.tc_id,
        "status": args.status,
        "flow": args.flow,
        "duration_ms": args.duration_ms,
        "actual": actual,
        "failed_step": cmd_info.get("failed_step"),
        "error_message": cmd_info.get("error_message"),
        "debug_message": cmd_info.get("debug_message"),
        "crash_count": crash_count,
        "http_error_count": http_errors,
        "filtered_log": "filtered.log",
        "raw_logcat": logcat_path.relative_to(tc_dir).as_posix() if logcat_path else None,
        "raw_maestro_log": maestro_log_path.relative_to(tc_dir).as_posix() if maestro_log_path else None,
        "screenshots": screenshots,
        "video": video_rel,
    }
    (tc_dir / "summary.json").write_text(
        json.dumps(summary, indent=2, ensure_ascii=False), encoding="utf-8"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())