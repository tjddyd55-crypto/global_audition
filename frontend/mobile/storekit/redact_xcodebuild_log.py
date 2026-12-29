#!/usr/bin/env python3
"""Print only safe xcodebuild summary lines. Never echo keyboard taps or typed secrets."""

import os
import re
import sys

SAFE_MARKERS = (
    "error:",
    "failed",
    "TEST FAILED",
    "TEST SUCCEEDED",
    "Failing tests:",
    "Reviewer ",
    "Login ",
    "Software keyboard",
    "Release bundle",
    "kind=api",
    "kind=other",
    "kind=missing",
    "emailMatch=",
)

DROP_PATTERNS = (
    re.compile(r'Tap "'),
    re.compile(r"Type '"),
)


def redacted_lines(text: str, secrets: list[str]) -> list[str]:
    kept: list[str] = []
    for raw in text.splitlines():
        line = raw
        for secret in secrets:
            if secret:
                line = line.replace(secret, "[redacted]")
        if any(pattern.search(line) for pattern in DROP_PATTERNS):
            continue
        if any(marker in line for marker in SAFE_MARKERS):
            kept.append(line)
    return kept


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: redact_xcodebuild_log.py <log-file>", file=sys.stderr)
        return 2
    path = sys.argv[1]
    try:
        text = open(path, encoding="utf-8", errors="replace").read()
    except OSError:
        print("xcodebuild log was not readable.", file=sys.stderr)
        return 1
    secrets = [
        os.environ.get("GA_REVIEWER_EMAIL", ""),
        os.environ.get("GA_REVIEWER_PASSWORD", ""),
    ]
    lines = redacted_lines(text, secrets)
    if not lines:
        print("xcodebuild finished with no safe summary lines.")
        return 0
    print("\n".join(lines))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
