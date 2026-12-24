#!/usr/bin/env python3
"""심사용 스크린샷 6장이 서로 다른 표준 iPhone PNG인지 확인한다."""

from __future__ import annotations

import hashlib
import struct
import sys
from pathlib import Path

EXPECTED_NAMES = (
    "credits_005.png",
    "credits_010.png",
    "credits_030.png",
    "credits_050.png",
    "credits_100.png",
    "credits_150.png",
)
ALLOWED_SIZES = {(1290, 2796), (1320, 2868)}
MIN_BYTES = 40_000
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


def png_size(path: Path) -> tuple[int, int]:
    data = path.read_bytes()
    if len(data) < 24 or data[:8] != PNG_SIGNATURE:
        raise SystemExit(f"{path.name} is not a PNG")
    width, height = struct.unpack(">II", data[16:24])
    return width, height


def verify_directory(directory: Path) -> None:
    hashes: dict[str, str] = {}
    for name in EXPECTED_NAMES:
        path = directory / name
        if not path.is_file():
            raise SystemExit(f"Missing screenshot: {name}")
        if path.stat().st_size < MIN_BYTES:
            raise SystemExit(f"{name} is too small to be a real simulator screenshot")
        size = png_size(path)
        if size not in ALLOWED_SIZES:
            raise SystemExit(f"{name} has unexpected resolution {size[0]}x{size[1]}")
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        if digest in hashes:
            raise SystemExit(f"{name} is identical to {hashes[digest]}")
        hashes[digest] = name
    extras = sorted(item.name for item in directory.glob("*.png") if item.name not in EXPECTED_NAMES)
    if extras:
        raise SystemExit(f"Unexpected PNG files: {', '.join(extras)}")


def main(argv: list[str]) -> None:
    if len(argv) != 2:
        raise SystemExit("usage: verify_screenshots.py <screenshot-dir>")
    verify_directory(Path(argv[1]))
    print("Verified 6 distinct App Store iPhone screenshots")


if __name__ == "__main__":
    main(sys.argv)
