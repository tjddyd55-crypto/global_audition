#!/usr/bin/env python3
"""xcresult 첨부에서 심사용 PNG 6장을 꺼낸다. 로그인 화면 첨부는 복사하지 않는다."""

from __future__ import annotations

import json
import shutil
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


def load_manifest(export_dir: Path) -> list[dict]:
    manifest_path = export_dir / "manifest.json"
    if not manifest_path.is_file():
        raise SystemExit(f"xcresult export manifest is missing: {manifest_path}")
    payload = json.loads(manifest_path.read_text(encoding="utf-8"))
    if not isinstance(payload, list):
        raise SystemExit("xcresult export manifest must be a list")
    return payload


def attachment_name(record: dict) -> str:
    raw = str(record.get("suggestedHumanReadableName") or record.get("name") or "")
    return Path(raw).name


def expected_screenshot_name(attachment: str) -> str | None:
    """xcresult는 credits_005.png 대신 credits_005_0_<id>.png 로 내보낼 수 있다."""
    stem = Path(attachment).stem
    for expected in EXPECTED_NAMES:
        sku = expected.removesuffix(".png")
        if stem == sku or stem.startswith(f"{sku}_") or expected in attachment:
            return expected
    return None


def collect_named_pngs(export_dir: Path) -> dict[str, Path]:
    found: dict[str, Path] = {}
    for test_record in load_manifest(export_dir):
        for attachment in test_record.get("attachments") or []:
            name = attachment_name(attachment)
            matched = expected_screenshot_name(name)
            if not matched:
                continue
            source = export_dir / str(attachment.get("exportedFileName") or "")
            if source.is_file():
                found[matched] = source
    return found


def export_named_screenshots(export_dir: Path, output_dir: Path) -> None:
    output_dir.mkdir(parents=True, exist_ok=True)
    found = collect_named_pngs(export_dir)
    missing = [name for name in EXPECTED_NAMES if name not in found]
    if missing:
        raise SystemExit(f"Missing screenshot attachments: {', '.join(missing)}")
    for name in EXPECTED_NAMES:
        shutil.copyfile(found[name], output_dir / name)


def main(argv: list[str]) -> None:
    if len(argv) != 3:
        raise SystemExit("usage: export_screenshots.py <xcresult-export-dir> <output-dir>")
    export_named_screenshots(Path(argv[1]), Path(argv[2]))


if __name__ == "__main__":
    main(sys.argv)
