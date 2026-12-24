#!/usr/bin/env bash
# GitHub Actions macos-15에서 실제 iOS 시뮬레이터로 App Review 인앱결제 스크린샷을 만든다.
# 비밀값은 환경 변수로만 받고 로그에 출력하지 않는다.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
STOREKIT_DIR="$ROOT/storekit"
IOS_DIR="$ROOT/ios"
WORK_DIR="${RUNNER_TEMP:-/tmp}/ga-iap-screenshots"
DERIVED_DATA="$WORK_DIR/DerivedData"
RESULT_BUNDLE="$WORK_DIR/IapReviewScreenshots.xcresult"
EXPORT_DIR="$WORK_DIR/xcresult-attachments"
OUTPUT_DIR="$WORK_DIR/screenshots"
DEVICE_NAME="iPhone 16 Pro Max"
PREFERRED_RUNTIME_PREFIX="iOS 18.5"

require_secret() {
  local name="$1"
  local value="${!name:-}"
  if [[ -z "$value" ]]; then
    echo "Missing required GitHub Actions secret: $name" >&2
    exit 1
  fi
}

select_xcode() {
  if [[ -d /Applications/Xcode_16.4.app ]]; then
    sudo xcode-select -s /Applications/Xcode_16.4.app/Contents/Developer
  fi
  xcodebuild -version
}

pick_runtime_id() {
  local preferred fallback
  preferred="$(xcrun simctl list runtimes available | awk -v prefix="$PREFERRED_RUNTIME_PREFIX" '
    index($0, prefix) && $0 ~ /com.apple.CoreSimulator.SimRuntime/ {
      print $NF
      exit
    }
  ')"
  if [[ -n "$preferred" ]]; then
    echo "$preferred"
    return
  fi
  fallback="$(xcrun simctl list runtimes available | awk '
    $0 ~ /^iOS 18/ && $0 ~ /com.apple.CoreSimulator.SimRuntime/ {
      print $NF
    }
  ' | tail -n 1)"
  if [[ -z "$fallback" ]]; then
    echo "No iOS 18 simulator runtime is available on this runner." >&2
    exit 1
  fi
  echo "$fallback"
}

boot_simulator() {
  local runtime_id="$1"
  local udid
  udid="$(xcrun simctl create "GA-IAP-Review" "$DEVICE_NAME" "$runtime_id")"
  xcrun simctl boot "$udid"
  xcrun simctl bootstatus "$udid" -b >&2
  echo "$udid"
}

prebuild_ios() {
  cd "$ROOT"
  npx expo prebuild --platform ios --non-interactive
}

prepare_storekit_project() {
  if ! ruby -e "require 'xcodeproj'" >/dev/null 2>&1; then
    gem install xcodeproj --no-document
  fi
  ruby "$STOREKIT_DIR/prepare-ios-storekit.rb"
  (
    cd "$IOS_DIR"
    pod install
  )
}

scheme_name() {
  local scheme
  scheme="$(basename "$(echo "$IOS_DIR"/*.xcodeproj)" .xcodeproj)"
  echo "$scheme"
}

run_ui_tests() {
  local udid="$1"
  local scheme
  scheme="$(scheme_name)"
  rm -rf "$RESULT_BUNDLE"
  # TEST_RUNNER_* 는 xcodebuild가 테스트 프로세스에만 넘긴다. 값을 로그에 쓰지 않는다.
  export TEST_RUNNER_GA_REVIEWER_EMAIL="${GA_REVIEWER_EMAIL}"
  export TEST_RUNNER_GA_REVIEWER_PASSWORD="${GA_REVIEWER_PASSWORD}"
  export FORCE_BUNDLING=1
  xcodebuild test \
    -workspace "$IOS_DIR/${scheme}.xcworkspace" \
    -scheme "$scheme" \
    -configuration Debug \
    -destination "id=${udid}" \
    -derivedDataPath "$DERIVED_DATA" \
    -resultBundlePath "$RESULT_BUNDLE" \
    -jobs 2 \
    ONLY_ACTIVE_ARCH=YES \
    CODE_SIGNING_ALLOWED=NO \
    CODE_SIGNING_REQUIRED=NO
}

export_and_verify() {
  rm -rf "$EXPORT_DIR" "$OUTPUT_DIR"
  mkdir -p "$EXPORT_DIR" "$OUTPUT_DIR"
  xcrun xcresulttool export attachments \
    --path "$RESULT_BUNDLE" \
    --output-path "$EXPORT_DIR"
  python3 "$STOREKIT_DIR/export_screenshots.py" "$EXPORT_DIR" "$OUTPUT_DIR"
  python3 "$STOREKIT_DIR/verify_screenshots.py" "$OUTPUT_DIR"
  echo "IAP_SCREENSHOT_DIR=$OUTPUT_DIR"
  if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
    echo "screenshot_dir=$OUTPUT_DIR" >> "$GITHUB_OUTPUT"
  fi
}

main() {
  require_secret GA_REVIEWER_EMAIL
  require_secret GA_REVIEWER_PASSWORD
  mkdir -p "$WORK_DIR"
  select_xcode
  local runtime_id udid
  runtime_id="$(pick_runtime_id)"
  echo "Using simulator runtime: $runtime_id"
  udid="$(boot_simulator "$runtime_id")"
  echo "Booted $DEVICE_NAME ($udid)"
  prebuild_ios
  prepare_storekit_project
  run_ui_tests "$udid"
  export_and_verify
}

main "$@"
