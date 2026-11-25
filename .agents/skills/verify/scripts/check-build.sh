#!/bin/sh
# Read-only build integrity check for AV-Movie feature verification.
# Verifies:
#   1. Exactly one Android device is connected via adb (or ANDROID_SERIAL).
#   2. Local debug APK exists (auto-detects newest between Gradle outputs/ and Android Studio intermediates/)
#      and is not stale vs app/src/main or app/build.gradle*.
#   3. Installed APK on device has the exact same SHA-256 bytes as the local APK.
#   4. Installed APK SHA-256 differs from last_verified_apk_sha256 in state.json (unless --force).
#
# Exit codes:
#   0  - Ready to verify
#   10 - Same build as previously verified (BLOCKED)
#   11 - App missing on device or APK mismatch vs local build (BLOCKED)
#   12 - Local APK missing or stale vs source files (BLOCKED)
#   13 - ADB missing or device count != 1 (BLOCKED)
set -eu

usage='usage: check-build.sh <feature-name> [--apk <path>] [--package <pkg>] [--force]'
[ $# -ge 1 ] || { echo "$usage" >&2; exit 2; }
feature=$1
shift

apk_path=""
pkg="com.av.movie"
force=0

while [ $# -gt 0 ]; do
  case "$1" in
    --apk) [ $# -ge 2 ] || { echo "$usage" >&2; exit 2; }; apk_path=$2; shift 2 ;;
    --package) [ $# -ge 2 ] || { echo "$usage" >&2; exit 2; }; pkg=$2; shift 2 ;;
    --force) force=1; shift ;;
    -h|--help) echo "$usage"; exit 0 ;;
    *) echo "unknown argument: $1" >&2; echo "$usage" >&2; exit 2 ;;
  esac
done

case "$pkg" in ''|*[!A-Za-z0-9._]*) echo "invalid package: $pkg" >&2; exit 2 ;; esac

# Auto-detect newest debug APK between Gradle assembleDebug and Android Studio Run output
if [ -z "$apk_path" ]; then
  cand_outputs="app/build/outputs/apk/debug/app-debug.apk"
  cand_interm="app/build/intermediates/apk/debug/app-debug.apk"
  if [ -f "$cand_outputs" ] && [ -f "$cand_interm" ]; then
    if [ "$cand_interm" -nt "$cand_outputs" ]; then
      apk_path="$cand_interm"
    else
      apk_path="$cand_outputs"
    fi
  elif [ -f "$cand_interm" ]; then
    apk_path="$cand_interm"
  else
    apk_path="$cand_outputs"
  fi
fi

echo "feature=$feature"
echo "package=$pkg"
echo "local_apk=$apk_path"

if ! command -v adb >/dev/null 2>&1; then
  echo "adb=missing"
  echo "status=blocked_adb_missing"
  exit 13
fi
echo "adb=ok"

device_list=$(adb devices 2>/dev/null || true)
devices=$(printf '%s\n' "$device_list" | awk -v serial="${ANDROID_SERIAL:-}" 'NR > 1 && $2 == "device" && (serial == "" || $1 == serial) { print $1 }')
unauthorized=$(printf '%s\n' "$device_list" | awk -v serial="${ANDROID_SERIAL:-}" 'NR > 1 && $2 == "unauthorized" && (serial == "" || $1 == serial) { print $1 }')
count=$(printf '%s' "$devices" | grep -c . || true)

echo "devices=$count"
[ -n "$unauthorized" ] && echo "unauthorized=$(printf '%s' "$unauthorized" | tr '\n' ',' | sed 's/,$//')"

if [ "$count" != "1" ]; then
  if [ "$count" = "0" ]; then
    echo "status=blocked_no_device"
  else
    echo "available_devices=$(printf '%s' "$devices" | tr '\n' ',' | sed 's/,$//')"
    echo "status=blocked_multiple_devices"
  fi
  exit 13
fi

export ANDROID_SERIAL="$devices"
echo "serial=$ANDROID_SERIAL"
model=$(adb shell getprop ro.product.model 2>/dev/null | tr -d '\r')
android_ver=$(adb shell getprop ro.build.version.release 2>/dev/null | tr -d '\r')
echo "device_model=$model"
echo "android_version=$android_ver"

if [ ! -f "$apk_path" ]; then
  echo "local_apk_missing=true"
  echo "status=blocked_local_apk_missing"
  exit 12
fi
echo "local_apk_missing=false"

stale_file=$(find app/src/main app/build.gradle app/build.gradle.kts -type f -newer "$apk_path" 2>/dev/null | head -n 1 || true)
if [ -n "$stale_file" ]; then
  echo "local_apk_stale=true"
  echo "stale_sample=$stale_file"
  echo "status=blocked_local_apk_stale"
  exit 12
fi
echo "local_apk_stale=false"

local_hash=$(shasum -a 256 "$apk_path" | awk '{print $1}')
echo "local_apk_sha256=$local_hash"

apk_paths=$(adb shell pm path "$pkg" 2>/dev/null | tr -d '\r' | sed -n 's/^package://p')
if [ -z "$apk_paths" ]; then
  echo "app=missing"
  echo "device_matches_local=false"
  echo "status=blocked_app_missing"
  exit 11
fi
echo "app=installed"

device_apk_path=$(printf '%s\n' "$apk_paths" | grep 'base\.apk$' | head -n 1 || true)
[ -n "$device_apk_path" ] || device_apk_path=$(printf '%s\n' "$apk_paths" | head -n 1)

device_hash=$(adb shell sha256sum "$device_apk_path" 2>/dev/null | tr -d '\r' | awk 'NR == 1 {print $1}')
if ! printf '%s\n' "$device_hash" | LC_ALL=C grep -Eq '^[0-9a-fA-F]{64}$'; then
  echo "device_apk_sha256=unavailable"
  echo "device_matches_local=unknown"
  echo "status=blocked_device_checksum_unavailable"
  exit 11
fi
echo "device_apk_sha256=$device_hash"

if [ "$local_hash" != "$device_hash" ]; then
  echo "device_matches_local=false"
  echo "status=blocked_device_mismatch"
  exit 11
fi
echo "device_matches_local=true"

state_file=".agents/verify/$feature/state.json"
last_hash=""
last_at=""
last_commit=""

if [ -f "$state_file" ]; then
  eval "$(python3 - "$state_file" <<'PY'
import json, shlex, sys
try:
    data = json.load(open(sys.argv[1], "r", encoding="utf-8"))
except Exception:
    data = {}
for k, var in [
    ("last_verified_apk_sha256", "last_hash"),
    ("last_verified_at", "last_at"),
    ("last_verified_commit", "last_commit"),
]:
    v = data.get(k) or ""
    print(f"{var}={shlex.quote(str(v))}")
PY
)"
fi

if [ -z "$last_hash" ]; then
  echo "last_verified_apk_sha256=none"
  echo "differs_from_last_verified=first_run"
  echo "status=ready"
  exit 0
fi

echo "last_verified_apk_sha256=$last_hash"
[ -n "$last_at" ] && echo "last_verified_at=$last_at"
[ -n "$last_commit" ] && echo "last_verified_commit=$last_commit"

if [ "$device_hash" = "$last_hash" ]; then
  echo "differs_from_last_verified=false"
  if [ "$force" = "1" ]; then
    echo "forced=true"
    echo "status=ready_forced"
    exit 0
  fi
  echo "status=blocked_same_build"
  exit 10
fi

echo "differs_from_last_verified=true"
echo "status=ready"
exit 0