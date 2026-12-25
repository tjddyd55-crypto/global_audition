#!/usr/bin/env bash
# libExpoIap.a 안에 OpenIAP.o가 두 번 들어가면 앱 링크가 duplicate symbol로 실패한다.
# 같은 멤버가 반복되면 첫 번째만 남겨 정적 라이브러리를 다시 만든다.
# 경로는 Debug/Release와 simulator SDK에 묶이지 않고 BUILT_PRODUCTS_DIR를 따른다.
set -euo pipefail

LIB="${1:-}"
if [[ -z "$LIB" ]]; then
  if [[ -n "${BUILT_PRODUCTS_DIR:-}" ]]; then
    LIB="${BUILT_PRODUCTS_DIR}/ExpoIap/libExpoIap.a"
  else
    echo "usage: repair-expoiap-archive.sh <libExpoIap.a>" >&2
    exit 1
  fi
fi

if [[ ! -f "$LIB" ]]; then
  echo "ExpoIap archive was not found: $LIB" >&2
  exit 1
fi

openiap_count="$(ar -t "$LIB" | grep -c '^OpenIAP\.o$' || true)"
if [[ "$openiap_count" -le 1 ]]; then
  echo "ExpoIap archive already has a single OpenIAP.o"
  exit 0
fi

WORKDIR="$(mktemp -d)"
cleanup() {
  rm -rf "$WORKDIR"
}
trap cleanup EXIT

echo "Repairing $LIB: OpenIAP.o count=${openiap_count}"
(
  cd "$WORKDIR"
  ar -t "$LIB" | awk 'NF && $0 !~ /^__.SYMDEF/ && !seen[$0]++ { print }' > members.txt
  while IFS= read -r member; do
    ar -p "$LIB" "$member" > "$member"
  done < members.txt
  # macOS/Linux 모두에서 동작하도록 libtool 대신 ar로 다시 묶는다.
  # shellcheck disable=SC2046
  ar rcs "$LIB.repaired" $(cat members.txt)
)

mv "$LIB.repaired" "$LIB"
repaired_count="$(ar -t "$LIB" | grep -c '^OpenIAP\.o$' || true)"
if [[ "$repaired_count" -ne 1 ]]; then
  echo "Failed to keep a single OpenIAP.o in $LIB" >&2
  exit 1
fi
echo "Repaired ExpoIap archive so OpenIAP.o is linked once"
