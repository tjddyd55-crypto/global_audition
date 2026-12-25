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
DIAG_DIR="$WORK_DIR/diagnostics"
DEVICE_NAME="iPhone 16 Pro Max"
PREFERRED_RUNTIME_PREFIXES=("iOS 26.2" "iOS 26.1" "iOS 26.0" "iOS 18.6" "iOS 18.5")

require_secret() {
  local name="$1"
  local value="${!name:-}"
  if [[ -z "$value" ]]; then
    echo "Missing required GitHub Actions secret: $name" >&2
    exit 1
  fi
}

select_xcode() {
  # Xcode 16.4 + static SPM은 ExpoIap가 OpenIAP.o를 두 번 아카이브하는 사례가 있다.
  # macos-15에 있는 Xcode 26.x를 우선 사용한다.
  local candidate
  for candidate in \
    /Applications/Xcode_26.3.app \
    /Applications/Xcode_26.2.app \
    /Applications/Xcode_26.1.1.app \
    /Applications/Xcode_26.0.1.app
  do
    if [[ -d "$candidate" ]]; then
      sudo xcode-select -s "$candidate/Contents/Developer"
      break
    fi
  done
  xcodebuild -version
}

pick_runtime_id() {
  local prefix runtime_id
  for prefix in "${PREFERRED_RUNTIME_PREFIXES[@]}"; do
    runtime_id="$(xcrun simctl list runtimes available | awk -v prefix="$prefix" '
      index($0, prefix) && $0 ~ /com.apple.CoreSimulator.SimRuntime/ {
        print $NF
        exit
      }
    ')"
    if [[ -n "$runtime_id" ]]; then
      echo "$runtime_id"
      return
    fi
  done
  echo "No supported iOS simulator runtime is available on this runner." >&2
  exit 1
}

boot_simulator() {
  local runtime_id="$1"
  local udid
  # 하드웨어 키보드가 연결되면 시뮬레이터 입력이 대문자와 기호를 빠뜨릴 수 있다.
  defaults write com.apple.iphonesimulator ConnectHardwareKeyboard -bool false
  killall Simulator >/dev/null 2>&1 || true
  udid="$(xcrun simctl create "GA-IAP-Review" "$DEVICE_NAME" "$runtime_id")"
  xcrun simctl boot "$udid"
  xcrun simctl bootstatus "$udid" -b >&2
  xcrun simctl spawn "$udid" defaults write .GlobalPreferences AppleLanguages -array en
  xcrun simctl spawn "$udid" defaults write .GlobalPreferences AppleLocale -string en_US
  # 시뮬레이터 키보드가 긴 이메일·비밀번호를 고치거나 글자를 빼지 않게 한다.
  xcrun simctl spawn "$udid" defaults write com.apple.Preferences KeyboardAutocorrection -bool NO
  xcrun simctl spawn "$udid" defaults write com.apple.Preferences KeyboardAutocapitalization -bool NO
  xcrun simctl spawn "$udid" defaults write com.apple.Preferences KeyboardCheckSpelling -bool NO
  xcrun simctl spawn "$udid" defaults write com.apple.Preferences KeyboardPrediction -bool NO
  xcrun simctl spawn "$udid" defaults write com.apple.Preferences KeyboardInlinePrediction -bool NO
  echo "$udid"
}

prebuild_ios() {
  cd "$ROOT"
  CI=1 npx expo prebuild --platform ios --non-interactive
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
  ruby "$STOREKIT_DIR/dedupe-expoiap-spm.rb"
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
  rm -rf "$RESULT_BUNDLE" "$DIAG_DIR"
  mkdir -p "$DIAG_DIR"
  # TEST_RUNNER_* 는 xcodebuild가 테스트 프로세스에만 넘긴다. 값을 로그에 쓰지 않는다.
  export TEST_RUNNER_GA_REVIEWER_EMAIL="${GA_REVIEWER_EMAIL}"
  export TEST_RUNNER_GA_REVIEWER_PASSWORD="${GA_REVIEWER_PASSWORD}"
  export TEST_RUNNER_IAP_DIAGNOSTICS_DIR="$DIAG_DIR"
  export EXPO_PUBLIC_IAP_REVIEW_DIAGNOSTICS=1
  local log_file="$WORK_DIR/xcodebuild-test.log"
  # Release는 시뮬레이터에서도 JS를 자동으로 넣고 DEV=false 프로덕션 번들을 만든다.
  # Debug + FORCE_BUNDLING은 DEV=true 번들이 되어 embedded 환경에서 DevTools 연결로 실패한다.
  # XCUITest 키 입력은 공개 로그에 남기지 않는다. 원본 로그는 업로드하지 않는 임시 파일에만 둔다.
  set +e
  xcodebuild test \
    -workspace "$IOS_DIR/${scheme}.xcworkspace" \
    -scheme "$scheme" \
    -configuration Release \
    -destination "id=${udid}" \
    -derivedDataPath "$DERIVED_DATA" \
    -resultBundlePath "$RESULT_BUNDLE" \
    -jobs 2 \
    ONLY_ACTIVE_ARCH=YES \
    CODE_SIGNING_ALLOWED=YES \
    CODE_SIGNING_REQUIRED=NO \
    CODE_SIGN_IDENTITY=- \
    CODE_SIGN_STYLE=Manual \
    DEVELOPMENT_TEAM= \
    >"$log_file" 2>&1
  local status=$?
  set -e
  print_safe_xcodebuild_summary "$log_file"
  if ! verify_bundle_api_host; then
    collect_failure_diagnostics "$udid"
    return 1
  fi
  if [[ "$status" -ne 0 ]]; then
    collect_failure_diagnostics "$udid"
    return 1
  fi
}

print_safe_xcodebuild_summary() {
  local log_file="$1"
  python3 "$STOREKIT_DIR/redact_xcodebuild_log.py" "$log_file"
}

verify_bundle_api_host() {
  local bundle
  bundle="$(find "$DERIVED_DATA" -name main.jsbundle -print -quit)"
  if [[ -z "$bundle" ]]; then
    echo "Release JS bundle was not found."
    return 1
  fi
  if ! grep -Fq "frontend-production-8613a.up.railway.app/api" "$bundle"; then
    echo "Release bundle does not contain the production API base URL."
    return 1
  fi
  echo "Release bundle contains the production API base URL."
}

collect_failure_diagnostics() {
  local udid="$1"
  mkdir -p "$DIAG_DIR"
  xcrun simctl io "$udid" screenshot "$DIAG_DIR/simulator-failure.png" || true
  {
    echo "IAP review screenshot workflow failed."
    echo "See ui-hierarchy.txt and the PNG files in this artifact."
    echo "Secrets are redacted from text diagnostics."
  } > "$DIAG_DIR/summary.txt"
  redact_diagnostics
  if [[ -n "${GITHUB_OUTPUT:-}" ]]; then
    echo "diagnostics_dir=$DIAG_DIR" >> "$GITHUB_OUTPUT"
  fi
}

redact_diagnostics() {
  python3 - "$DIAG_DIR" <<'PY'
import os, pathlib, sys
root = pathlib.Path(sys.argv[1])
secrets = [os.environ.get("GA_REVIEWER_EMAIL", ""), os.environ.get("GA_REVIEWER_PASSWORD", "")]
for path in root.rglob("*"):
    if not path.is_file() or path.suffix.lower() not in {".txt", ".json", ".log"}:
        continue
    text = path.read_text(encoding="utf-8", errors="replace")
    for secret in secrets:
        if secret:
            text = text.replace(secret, "[redacted]")
    kept = []
    for line in text.splitlines():
        if 'Tap "' in line or "Type '" in line:
            continue
        kept.append(line)
    path.write_text("\n".join(kept) + "\n", encoding="utf-8")
PY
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
    echo "diagnostics_dir=$DIAG_DIR" >> "$GITHUB_OUTPUT"
  fi
}

main() {
  require_secret GA_REVIEWER_EMAIL
  require_secret GA_REVIEWER_PASSWORD
  export EXPO_PUBLIC_IAP_REVIEW_DIAGNOSTICS=1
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
