#!/bin/sh
# Builds the tests and runs them in a simulator.
#
# The Kotlin Toolchain starts tvOS and watchOS tests directly on the Mac instead of in a simulator, so they crash.
#
# Usage: .github/run-simulator-tests.sh <tvOS|watchOS>
set -eu
os=$1
case $os in
  tvOS) task=linkTvosSimulatorArm64TestDebug ;;
  watchOS) task=linkWatchosSimulatorArm64TestDebug ;;
  *) echo "Unknown simulator: $os" >&2; exit 2 ;;
esac

device=$(xcrun simctl list devices available --json |
  jq -r --arg os "SimRuntime.$os-" '[.devices | to_entries[] | select(.key | contains($os)) | .value[].udid][0] // empty')
if [ -z "$device" ]; then
  echo "No available $os simulator" >&2
  exit 1
fi

./kotlin task ":infinite-numbers:$task"
xcrun simctl spawn --standalone "$device" "$PWD/build/tasks/_infinite-numbers_$task/infinite-numbers_test.kexe"
