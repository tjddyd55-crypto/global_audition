#!/usr/bin/env python3
"""Generate mobile/web brand icons from the approved spotlight source asset."""
from __future__ import annotations

import argparse
import base64
import math
from pathlib import Path

from PIL import Image

SOURCE_DEFAULT = Path('/cursor/stores/bot/ga-brand/icon-source-spotlight.jpg')
SAFE_FRACTION = 0.66


def color_dist(c1: tuple[int, int, int], c2: tuple[int, int, int]) -> float:
    return math.sqrt(sum((a - b) ** 2 for a, b in zip(c1, c2)))


def sample_background_rgb(img: Image.Image) -> tuple[int, int, int]:
    w, h = img.size
    points = [
        (2, 2),
        (w - 3, 2),
        (2, h - 3),
        (w - 3, h - 3),
        (w // 2, 2),
        (w // 2, h - 3),
    ]
    rgb = img.convert('RGB')
    sums = [0, 0, 0]
    for x, y in points:
        r, g, b = rgb.getpixel((x, y))
        sums[0] += r
        sums[1] += g
        sums[2] += b
    n = len(points)
    return (sums[0] // n, sums[1] // n, sums[2] // n)


def remove_purple_background(img: Image.Image, tolerance: float = 52.0) -> Image.Image:
    rgba = img.convert('RGBA')
    bg = sample_background_rgb(img)
    pixels = rgba.load()
    w, h = rgba.size
    for y in range(h):
        for x in range(w):
            r, g, b, _a = pixels[x, y]
            lum = 0.299 * r + 0.587 * g + 0.114 * b
            if lum > 235:
                pixels[x, y] = (r, g, b, 255)
                continue
            if color_dist((r, g, b), bg) <= tolerance:
                pixels[x, y] = (0, 0, 0, 0)
            else:
                pixels[x, y] = (r, g, b, 255)
    return rgba


def bounding_box_alpha(img: Image.Image) -> tuple[int, int, int, int]:
    alpha = img.split()[-1]
    return alpha.getbbox() or (0, 0, img.size[0], img.size[1])


def fit_in_safe_zone(foreground: Image.Image, canvas: int = 1024) -> Image.Image:
    bbox = bounding_box_alpha(foreground)
    cropped = foreground.crop(bbox)
    inner = int(round(canvas * SAFE_FRACTION))
    cw, ch = cropped.size
    scale = min(inner / cw, inner / ch)
    nw, nh = max(1, int(round(cw * scale))), max(1, int(round(ch * scale)))
    resized = cropped.resize((nw, nh), Image.Resampling.LANCZOS)
    out = Image.new('RGBA', (canvas, canvas), (0, 0, 0, 0))
    out.paste(resized, ((canvas - nw) // 2, (canvas - nh) // 2), resized)
    return out


def resize_opaque(img: Image.Image, size: int) -> Image.Image:
    return img.convert('RGB').resize((size, size), Image.Resampling.LANCZOS)


def write_png_svg(png_path: Path, svg_path: Path, *, maskable: bool = False) -> None:
    data = base64.b64encode(png_path.read_bytes()).decode('ascii')
    if maskable:
        # Android maskable: full-bleed artwork centered in 512 canvas (already padded in PNG).
        view = '0 0 512 512'
    else:
        view = '0 0 512 512'
    svg = (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{view}">'
        f'<image href="data:image/png;base64,{data}" width="512" height="512"/>'
        f'</svg>'
    )
    svg_path.write_text(svg, encoding='utf-8')


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument('--source', type=Path, default=SOURCE_DEFAULT)
    parser.add_argument('--mobile-assets', type=Path, default=Path('frontend/mobile/assets'))
    parser.add_argument('--web-icons', type=Path, default=Path('frontend/web/public/icons'))
    parser.add_argument('--store-assets', type=Path, default=Path('docs/store-assets'))
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parents[3]
    source = args.source if args.source.is_absolute() else repo_root / args.source
    if not source.is_file():
        raise SystemExit(f'Source icon missing: {source}')

    src = Image.open(source)
    if src.size != (1024, 1024):
        src = src.resize((1024, 1024), Image.Resampling.LANCZOS)

    mobile_assets = args.mobile_assets if args.mobile_assets.is_absolute() else repo_root / args.mobile_assets
    web_icons = args.web_icons if args.web_icons.is_absolute() else repo_root / args.web_icons
    store_assets = args.store_assets if args.store_assets.is_absolute() else repo_root / args.store_assets
    mobile_assets.mkdir(parents=True, exist_ok=True)
    web_icons.mkdir(parents=True, exist_ok=True)
    store_assets.mkdir(parents=True, exist_ok=True)

    icon = src.convert('RGB')
    icon.save(mobile_assets / 'icon.png', format='PNG')

    foreground = remove_purple_background(src)
    adaptive = fit_in_safe_zone(foreground, 1024)
    adaptive.save(mobile_assets / 'adaptive-icon.png', format='PNG')

    splash = fit_in_safe_zone(foreground, 1024)
    splash.save(mobile_assets / 'splash-icon.png', format='PNG')

    favicon = resize_opaque(icon, 48)
    favicon.save(mobile_assets / 'favicon.png', format='PNG')

    for size, name in ((192, 'icon-192.png'), (512, 'icon-512.png')):
        resize_opaque(icon, size).save(web_icons / name, format='PNG')

    maskable = resize_opaque(icon, 512)
    maskable.save(web_icons / 'icon-maskable-512.png', format='PNG')
    resize_opaque(icon, 180).save(web_icons / 'apple-touch-icon.png', format='PNG')

    write_png_svg(web_icons / 'icon-512.png', web_icons / 'icon.svg', maskable=False)
    write_png_svg(web_icons / 'icon-maskable-512.png', web_icons / 'icon-maskable.svg', maskable=True)

    icon.save(store_assets / 'play-store-icon-512.png', format='PNG')

    app_dir = repo_root / 'frontend/web/src/app'
    app_dir.mkdir(parents=True, exist_ok=True)
    resize_opaque(icon, 32).save(app_dir / 'icon.png', format='PNG')
    resize_opaque(icon, 180).save(app_dir / 'apple-icon.png', format='PNG')

    print('Generated brand icons OK')


if __name__ == '__main__':
    main()