#!/bin/sh
# Executes a single test case flow via Maestro CLI while recording Android screen video,
# capturing final actual screenshot, and filtering failure logs automatically.
set -eu

usage='usage: run-tc.sh --feature <name> --run-id <id> --tc <TC-NNN> --flow <path.yaml> [--device <serial>] [--package <pkg>] [--keep-pass-video]'
feature=""
run_id=""
tc=""
flow=""
device="${ANDROID_SERIAL:-}"
pkg="com.av.movie"
keep_pass_video=0

while [ $# -gt 0 ]; do
  case "$1" in
    --feature) feature=$2; shift 2 ;;
    --run-id) run_id=$2; shift 2 ;;
    --tc) tc=$2; shift 2 ;;
    --flow) flow=$2; shift 2 ;;
    --device) device=$2; shift 2 ;;
    --package) pkg=$2; shift 2 ;;
    --keep-pass-video) keep_pass_video=1; shift ;;
    -h|--help) echo "$usage"; exit 0 ;;
    *) echo "unknown argument: $1" >&2; echo "$usage" >&2; exit 2 ;;
  esac
done

[ -n "$feature" ] && [ -n "$run_id" ] && [ -n "$tc" ] && [ -n "$flow" ] || { echo "$usage" >&2; exit 2; }
[ -f "$flow" ] || { echo "flow file not found: $flow" >&2; exit 2; }

here=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)

# Resolve JAVA_HOME automatically so Maestro CLI works in non-interactive shells
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
  for candidate in \
    "/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home" \
    "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
    "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" \
    "/Applications/Android Studio.app/Contents/jbr/Contents/Home"
  do
    if [ -x "$candidate/bin/java" ]; then
      export JAVA_HOME="$candidate"
      export PATH="$JAVA_HOME/bin:$PATH"
      break
    fi
  done
fi

command -v maestro >/dev/null 2>&1 || { echo "maestro CLI not found in PATH" >&2; exit 2; }
command -v adb >/dev/null 2>&1 || { echo "adb not found in PATH" >&2; exit 2; }

if [ -z "$device" ]; then
  device=$(adb devices | awk 'NR > 1 && $2 == "device" { print $1; exit }')
fi
[ -n "$device" ] || { echo "no Android device connected" >&2; exit 2; }

export ANDROID_SERIAL="$device"

tc_dir=".agents/verify/$feature/runs/$run_id/$tc"
maestro_out="$tc_dir/maestro-output"
mkdir -p "$maestro_out"

remote_mp4="/sdcard/av_verify_${tc}_${run_id}.mp4"
rec_pid=""

stop_recording() {
  if [ -n "$rec_pid" ]; then
    # Send SIGINT to screenrecord on device so MP4 moov atom finalizes cleanly
    adb -s "$device" shell "pkill -2 screenrecord" >/dev/null 2>&1 || true
    sleep 1
    kill "$rec_pid" >/dev/null 2>&1 || true
    wait "$rec_pid" >/dev/null 2>&1 || true
    rec_pid=""
    adb -s "$device" pull "$remote_mp4" "$tc_dir/repro.mp4" >/dev/null 2>&1 || true
    adb -s "$device" shell rm -f "$remote_mp4" >/dev/null 2>&1 || true
    if [ -f "$tc_dir/repro.mp4" ] && [ ! -s "$tc_dir/repro.mp4" ]; then
      rm -f "$tc_dir/repro.mp4"
    fi
  fi
}
trap 'stop_recording' EXIT

# Start background screen recording on device (max 3 min per single TC)
adb -s "$device" shell screenrecord --bit-rate 2000000 --time-limit 180 "$remote_mp4" >/dev/null 2>&1 &
rec_pid=$!

start_ms=$(python3 -c 'import time; print(int(time.time() * 1000))')

set +e
maestro test --device "$device" --test-output-dir "$maestro_out" "$flow" >"$tc_dir/maestro-cli.log" 2>&1
maestro_exit=$?
set -e

end_ms=$(python3 -c 'import time; print(int(time.time() * 1000))')
duration_ms=$((end_ms - start_ms))

# Finalize screen recording and capture actual final screenshot
stop_recording

adb -s "$device" exec-out 'screencap -p 2>/dev/null' > "$tc_dir/actual.png.part" || true
if [ -s "$tc_dir/actual.png.part" ] && [ "$(head -c 4 "$tc_dir/actual.png.part" | tail -c 3)" = "PNG" ]; then
  mv "$tc_dir/actual.png.part" "$tc_dir/actual.png"
else
  rm -f "$tc_dir/actual.png.part"
fi

if [ "$maestro_exit" -eq 0 ]; then
  status="PASS"
  if [ "$keep_pass_video" -eq 0 ] && [ -f "$tc_dir/repro.mp4" ]; then
    rm -f "$tc_dir/repro.mp4"
  fi
else
  status="FAIL"
fi

# Extract structured summary & filtered bug-inspection log
python3 "$here/filter-log.py" \
  --tc-dir "$tc_dir" \
  --tc-id "$tc" \
  --flow "$flow" \
  --status "$status" \
  --duration-ms "$duration_ms" \
  --package "$pkg"

echo "tc=$tc"
echo "status=$status"
echo "duration_ms=$duration_ms"
echo "tc_dir=$tc_dir"
[ -f "$tc_dir/actual.png" ] && echo "actual_screenshot=$tc_dir/actual.png"
[ -f "$tc_dir/repro.mp4" ] && echo "repro_video=$tc_dir/repro.mp4"
[ -f "$tc_dir/filtered.log" ] && echo "filtered_log=$tc_dir/filtered.log"
echo "summary_json=$tc_dir/summary.json"
exit 0