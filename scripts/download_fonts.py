#!/usr/bin/env python3
"""
Скачивает открытые (OFL) TTF-шрифты (Noto Sans и JetBrains Mono с кириллицей + латиницей,
а также Noto Sans Symbols / Symbols 2 / Runic для всех значков интерфейса)
в `src/wasmJsMain/resources/fonts/` и проверяет в таблице `cmap` полное покрытие всех символов UI.
"""

from __future__ import annotations

import re
import struct
import urllib.parse
import urllib.request
from pathlib import Path

TTF_USER_AGENT = "curl/8.0"

GOOGLE_CSS_FONTS = [
    ("NotoSans-Regular.ttf", "Noto Sans", "400", "latin,latin-ext,cyrillic,cyrillic-ext", "АЯая№—"),
    ("NotoSans-Bold.ttf", "Noto Sans", "700", "latin,latin-ext,cyrillic,cyrillic-ext", "АЯая№—"),
    ("JetBrainsMono-Regular.ttf", "JetBrains Mono", "400", "latin,latin-ext,cyrillic,cyrillic-ext", "АЯая09→"),
    ("JetBrainsMono-Bold.ttf", "JetBrains Mono", "700", "latin,latin-ext,cyrillic,cyrillic-ext", "АЯая09→"),
]

DIRECT_GITHUB_FONTS = [
    (
        "NotoSansSymbols-Regular.ttf",
        "https://raw.githubusercontent.com/google/fonts/main/ofl/notosanssymbols/NotoSansSymbols%5Bwght%5D.ttf",
        "",
    ),
    (
        "NotoSansSymbols2-Regular.ttf",
        "https://raw.githubusercontent.com/google/fonts/main/ofl/notosanssymbols2/NotoSansSymbols2-Regular.ttf",
        "",
    ),
    (
        "NotoSansRunic-Regular.ttf",
        "https://raw.githubusercontent.com/google/fonts/main/ofl/notosansrunic/NotoSansRunic-Regular.ttf",
        "ᚱ",
    ),
    (
        "NotoSansMath-Regular.ttf",
        "https://raw.githubusercontent.com/google/fonts/main/ofl/notosansmath/NotoSansMath-Regular.ttf",
        "⇄⧉",
    ),
]

ALL_UI_REQUIRED_CHARS = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя·×ᚱ–—№→⇄−≤≥△▾◆◇◈◉◎♛♦⚔⚙⚶⛨✓✦❖⧉⬢"


def parse_ttf_codepoints(data: bytes) -> set[int]:
    """Извлекает поддерживаемые Unicode codepoints из таблицы cmap (format 4 и format 12) TTF-файла."""
    num_tables = struct.unpack_from(">H", data, 4)[0]
    cmap_offset = None
    for i in range(num_tables):
        tag, _, offset, _ = struct.unpack_from(">4sIII", data, 12 + i * 16)
        if tag == b"cmap":
            cmap_offset = offset
            break
    if cmap_offset is None:
        return set()

    _, num_subtables = struct.unpack_from(">HH", data, cmap_offset)
    codepoints: set[int] = set()
    for i in range(num_subtables):
        platform_id, encoding_id, sub_rel = struct.unpack_from(">HHI", data, cmap_offset + 4 + i * 8)
        if (platform_id, encoding_id) not in {(0, 3), (0, 4), (3, 1), (3, 10)}:
            continue
        sub = cmap_offset + sub_rel
        fmt = struct.unpack_from(">H", data, sub)[0]
        if fmt == 4:
            seg_count = struct.unpack_from(">H", data, sub + 6)[0] // 2
            end_pos = sub + 14
            start_pos = end_pos + 2 + seg_count * 2
            for s in range(seg_count):
                end_c = struct.unpack_from(">H", data, end_pos + s * 2)[0]
                start_c = struct.unpack_from(">H", data, start_pos + s * 2)[0]
                if start_c != 0xFFFF:
                    codepoints.update(range(start_c, end_c + 1))
        elif fmt == 12:
            num_groups = struct.unpack_from(">I", data, sub + 12)[0]
            for g in range(num_groups):
                start_c, end_c, _ = struct.unpack_from(">III", data, sub + 16 + g * 12)
                codepoints.update(range(start_c, end_c + 1))
    return codepoints


def fetch_google_css_ttf(family: str, weight: str, subset: str) -> bytes:
    fam_q = urllib.parse.quote(f"{family}:{weight}")
    sub_q = urllib.parse.quote(subset)
    css_url = f"https://fonts.googleapis.com/css?family={fam_q}&subset={sub_q}"
    req = urllib.request.Request(css_url, headers={"User-Agent": TTF_USER_AGENT})
    with urllib.request.urlopen(req, timeout=30) as resp:
        css = resp.read().decode("utf-8")

    match = re.search(r"url\((https://fonts\.gstatic\.com/[^)]+\.ttf)\)", css)
    if not match:
        raise RuntimeError(f"Could not find TTF URL in CSS for {family}:{weight}")

    ttf_req = urllib.request.Request(match.group(1), headers={"User-Agent": TTF_USER_AGENT})
    with urllib.request.urlopen(ttf_req, timeout=30) as resp:
        return resp.read()


def fetch_direct(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "POE2Themis-FontFetcher/1.0"})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return resp.read()


def ensure_font(target: Path, required_chars: str, loader) -> set[int]:
    if target.exists() and target.stat().st_size > 35_000 or (target.name == "NotoSansRunic-Regular.ttf" and target.exists() and target.stat().st_size > 5_000):
        existing_cps = parse_ttf_codepoints(target.read_bytes())
        if all(ord(ch) in existing_cps for ch in required_chars):
            print(f"Verified existing: {target.name} ({target.stat().st_size} bytes, {len(existing_cps)} glyphs)")
            return existing_cps

    print(f"Downloading {target.name}...")
    data = loader()
    cps = parse_ttf_codepoints(data)
    missing = [ch for ch in required_chars if ord(ch) not in cps]
    if missing:
        raise RuntimeError(f"{target.name} is missing required glyphs: {missing}")
    target.write_bytes(data)
    print(f"Saved & verified {target.name} ({len(data)} bytes, {len(cps)} glyphs)")
    return cps


def main() -> int:
    fonts_dir = Path("src/wasmJsMain/resources/fonts")
    fonts_dir.mkdir(parents=True, exist_ok=True)
    union_cps: set[int] = set()

    for filename, family, weight, subset, req_chars in GOOGLE_CSS_FONTS:
        union_cps |= ensure_font(
            fonts_dir / filename,
            req_chars,
            lambda f=family, w=weight, s=subset: fetch_google_css_ttf(f, w, s),
        )

    for filename, url, req_chars in DIRECT_GITHUB_FONTS:
        union_cps |= ensure_font(
            fonts_dir / filename,
            req_chars,
            lambda u=url: fetch_direct(u),
        )

    missing_total = [f"{ch} (U+{ord(ch):04X})" for ch in ALL_UI_REQUIRED_CHARS if ord(ch) not in union_cps]
    if missing_total:
        raise RuntimeError(f"Union of downloaded fonts is missing UI glyphs: {missing_total}")
    print("All Cyrillic and UI symbol glyphs verified across font bundle.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
