#!/usr/bin/env bash
# Waits until the CI emulator is really ready for instrumented tests, after the emulator runner has reported
# "Emulator booted." (sys.boot_completed=1). On the manual run of 2026-10-09 the system was still settling for about
# 45 seconds after that (the emulator's own "am broadcast ... multidisplay.START" timed out repeatedly), the Android
# Gradle plugin's device-property read timed out (ddmlib ShellCommandUnresponsiveException), and the first module's
# connected tests were skipped with "Unknown API Level" (RISK-052, V0.5 build step 9c).
#
# Ready means: three checks in a row, CHECK_INTERVAL_SECONDS apart, in which ALL of these succeed:
#   1. getprop sys.boot_completed is 1;
#   2. getprop ro.build.version.sdk equals the expected API level (the argument);
#   3. "pm path android" succeeds (the package manager answers);
#   4. an "am broadcast" of an intent nobody receives completes within COMMAND_TIMEOUT_SECONDS (the activity
#      manager answers; the broadcast has no receiver and changes nothing).
#   5. only with --user-storage (V0.95, the API 37 job): getprop sys.user.0.ce_available is "true", so user 0's
#      credential-encrypted storage is unlocked and every package's /data/user/0/<package> exists. On the first API 37
#      run (2026-10-17) the framework restarted between two modules' test runs, and :core:data's tests started before
#      user 0's storage was prepared again ("mkdir failed: ENOENT" for /data/user/0/<test package>/databases).
#      The system server's pid is printed with each check, so a restart between two waits shows in the log.
# Fails with a GitHub ::error and the last check's output if that does not happen within TOTAL_TIMEOUT_SECONDS.
#
# Usage: bash .github/scripts/wait-for-emulator.sh <api level> [--user-storage]
set -u

readonly EXPECTED_API="${1:?usage: wait-for-emulator.sh <api level> [--user-storage]}"
readonly USER_STORAGE="${2:-}"
readonly TOTAL_TIMEOUT_SECONDS=300
readonly CHECK_INTERVAL_SECONDS=5
readonly COMMAND_TIMEOUT_SECONDS=10
readonly REQUIRED_PASSES=3
readonly PING_ACTION="com.teckflame.netmeter.ci.READINESS_PING"

adb="${ANDROID_HOME:-}/platform-tools/adb"
[ -x "$adb" ] || adb="$(command -v adb)"

start=$(date +%s)
passes=0
last=""

# One adb shell command with a time limit; prints its output without carriage returns.
run() {
    timeout "$COMMAND_TIMEOUT_SECONDS" "$adb" shell "$@" 2>&1 | tr -d '\r'
    return "${PIPESTATUS[0]}"
}

check() {
    local boot sdk pm broadcast ce="-" server="-" ok=0
    boot=$(run getprop sys.boot_completed) || ok=1
    sdk=$(run getprop ro.build.version.sdk) || ok=1
    pm=$(run pm path android) || ok=1
    broadcast=$(run am broadcast -a "$PING_ACTION") || ok=1
    [ "$boot" = "1" ] || ok=1
    if [ -z "$sdk" ] || [ "$sdk" != "$EXPECTED_API" ]; then ok=1; fi
    case "$pm" in package:*) ;; *) ok=1 ;; esac
    case "$broadcast" in *"Broadcast completed"*) ;; *) ok=1 ;; esac
    if [ "$USER_STORAGE" = "--user-storage" ]; then
        ce=$(run getprop sys.user.0.ce_available) || ok=1
        server=$(run pidof system_server) || server="?"
        [ "$ce" = "true" ] || ok=1
    fi
    last="sys.boot_completed='$boot' ro.build.version.sdk='$sdk' (expected $EXPECTED_API) pm path android='${pm%%$'\n'*}' am broadcast='${broadcast//$'\n'/ | }'"
    if [ "$USER_STORAGE" = "--user-storage" ]; then
        last="$last sys.user.0.ce_available='$ce' system_server pid='$server'"
    fi
    return "$ok"
}

echo "Waiting for the emulator to be ready (API $EXPECTED_API): $REQUIRED_PASSES checks in a row, ${CHECK_INTERVAL_SECONDS}s apart, at most ${TOTAL_TIMEOUT_SECONDS}s"
timeout "$TOTAL_TIMEOUT_SECONDS" "$adb" wait-for-device || true
while :; do
    elapsed=$(( $(date +%s) - start ))
    if check; then
        passes=$(( passes + 1 ))
        echo "[${elapsed}s] ready check $passes/$REQUIRED_PASSES passed: $last"
        if [ "$passes" -ge "$REQUIRED_PASSES" ]; then
            echo "Emulator ready after ${elapsed}s (API $EXPECTED_API)."
            exit 0
        fi
    else
        if [ "$passes" -gt 0 ]; then
            echo "[${elapsed}s] ready check failed after $passes pass(es); starting the count again"
        fi
        passes=0
        echo "[${elapsed}s] not ready yet: $last"
    fi
    if [ "$elapsed" -ge "$TOTAL_TIMEOUT_SECONDS" ]; then
        echo "::error title=Emulator not ready::The emulator did not answer reliably within ${TOTAL_TIMEOUT_SECONDS}s after boot. Last check: $last"
        exit 1
    fi
    sleep "$CHECK_INTERVAL_SECONDS"
done
