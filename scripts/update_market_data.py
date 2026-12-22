#!/usr/bin/env python3
"""
Скачивает часовые снимки рынка PoE 2 с GGG (web.poecdn.com) и каталог poe.ninja,
сохраняя компактные статические JSON-файлы в `data/` для раздачи через GitHub Pages.

Не требует сторонних библиотек (только стандартная библиотека Python 3).
"""

from __future__ import annotations

import argparse
import gzip
import hashlib
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

GGG_BASE_URL = "https://web.poecdn.com/api/currency-exchange/poe2"
POE_NINJA_BASE_URL = "https://poe.ninja/poe2/api/economy/exchange/current/overview"
USER_AGENT = "POE2Themis/1.0 (+https://github.com; hourly static snapshot updater)"
SECONDS_PER_HOUR = 3600

POE_NINJA_TYPES = [
    "Currency",
    "Fragments",
    "Essences",
    "Delirium",
    "Breach",
    "Abyss",
    "Runes",
    "SoulCores",
    "Idols",
    "UncutGems",
    "Expedition",
    "Ritual",
    "Verisium",
    "LineageSupportGems",
]


def latest_completed_utc_hour(now_epoch: int | None = None) -> int:
    now_sec = int(time.time()) if now_epoch is None else int(now_epoch)
    current_hour_start = (now_sec // SECONDS_PER_HOUR) * SECONDS_PER_HOUR
    return current_hour_start - SECONDS_PER_HOUR


def http_get_bytes(url: str, accept: str = "application/json", max_retries: int = 3, timeout: int = 30) -> bytes:
    headers = {
        "User-Agent": USER_AGENT,
        "Accept": accept,
        "Accept-Encoding": "gzip",
    }
    last_err: Exception | None = None
    for attempt in range(max_retries):
        req = urllib.request.Request(url, headers=headers)
        try:
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                raw = resp.read()
                if resp.headers.get("Content-Encoding", "").lower() == "gzip":
                    raw = gzip.decompress(raw)
                return raw
        except urllib.error.HTTPError as err:
            last_err = err
            retryable = err.code == 429 or (500 <= err.code <= 599)
            if not retryable or attempt == max_retries - 1:
                raise
            retry_after = err.headers.get("Retry-After")
            wait_sec = float(retry_after) if (retry_after and retry_after.isdigit()) else 2.0 * (attempt + 1)
            time.sleep(min(wait_sec, 30.0))
        except Exception as err:
            last_err = err
            if attempt == max_retries - 1:
                raise
            time.sleep(2.0 * (attempt + 1))
    raise RuntimeError(f"Failed to fetch {url}: {last_err}")


def compress_ggg_hour(timestamp: int, raw_dto: dict) -> tuple[dict, set[str]]:
    leagues: list[str] = []
    league_idx: dict[str, int] = {}
    currencies: list[str] = []
    currency_idx: dict[str, int] = {}
    entries: list[dict] = []

    def get_league_id(name: str) -> int:
        idx = league_idx.get(name)
        if idx is None:
            idx = len(leagues)
            leagues.append(name)
            league_idx[name] = idx
        return idx

    def get_currency_id(cid: str) -> int:
        idx = currency_idx.get(cid)
        if idx is None:
            idx = len(currencies)
            currencies.append(cid)
            currency_idx[cid] = idx
        return idx

    for m in raw_dto.get("markets", []):
        league = (m.get("league") or "").strip()
        pair = m.get("market_pair") or []
        market_id = (m.get("market_id") or "").strip()
        if not league or not market_id or len(pair) != 2:
            continue
        ca = (pair[0] or "").strip()
        cb = (pair[1] or "").strip()
        if not ca or not cb or ca == cb:
            continue

        vol = m.get("volume_traded") or {}
        lstock = m.get("lowest_stock") or {}
        hstock = m.get("highest_stock") or {}
        lratio = m.get("lowest_ratio") or {}
        hratio = m.get("highest_ratio") or {}

        item: dict = {
            "l": get_league_id(league),
            "a": get_currency_id(ca),
            "b": get_currency_id(cb),
            "va": int(vol.get(ca, 0) or 0),
            "vb": int(vol.get(cb, 0) or 0),
            "lsa": int(lstock.get(ca, 0) or 0),
            "lsb": int(lstock.get(cb, 0) or 0),
            "hsa": int(hstock.get(ca, 0) or 0),
            "hsb": int(hstock.get(cb, 0) or 0),
            "lra": float(lratio.get(ca, 0.0) or 0.0),
            "lrb": float(lratio.get(cb, 0.0) or 0.0),
            "hra": float(hratio.get(ca, 0.0) or 0.0),
            "hrb": float(hratio.get(cb, 0.0) or 0.0),
        }
        if market_id != f"{ca}|{cb}":
            item["id"] = market_id
        entries.append(item)

    compact = {
        "timestamp": timestamp,
        "leagues": leagues,
        "currencies": currencies,
        "entries": entries,
    }
    return compact, set(leagues)


def build_existing_icon_index(icons_dir: Path) -> dict[str, str]:
    index: dict[str, str] = {}
    if not icons_dir.is_dir():
        return index
    for p in icons_dir.iterdir():
        if not p.is_file():
            continue
        stem = p.stem.lower()
        base_stem = stem.rsplit("_", 1)[0]
        index.setdefault(stem, p.name)
        index.setdefault(base_stem, p.name)
    return index


def resolve_or_mirror_icon(
    image_url: str,
    icons_dir: Path,
    icon_index: dict[str, str],
    mirror_missing: bool,
) -> str:
    if not image_url:
        return ""
    if image_url.startswith("icons/"):
        return image_url

    full_url = image_url if image_url.startswith("http") else f"https://web.poecdn.com{image_url}"
    file_part = full_url.rsplit("/", 1)[-1].split("?", 1)[0]
    stem = file_part.rsplit(".", 1)[0].lower()
    if stem in icon_index:
        return f"icons/{icon_index[stem]}"

    if not mirror_missing:
        return ""

    ext = file_part.rsplit(".", 1)[-1].lower() if "." in file_part else "png"
    if ext not in {"png", "webp", "jpg", "jpeg", "gif"}:
        ext = "png"
    digest = hashlib.sha256(full_url.encode("utf-8")).hexdigest()[:12]
    safe_stem = "".join(ch for ch in stem if ch.isalnum())[:24] or "icon"
    local_name = f"{safe_stem}_{digest}.{ext}"
    target = icons_dir / local_name
    if not target.exists():
        try:
            raw = http_get_bytes(full_url, accept="image/webp,image/png,image/*", max_retries=2, timeout=15)
            if raw:
                icons_dir.mkdir(parents=True, exist_ok=True)
                target.write_bytes(raw)
        except Exception:
            return ""
    if target.exists():
        icon_index[stem] = local_name
        return f"icons/{local_name}"
    return ""


def fetch_poe_ninja_catalog(
    leagues: list[str],
    icons_dir: Path,
    mirror_missing_icons: bool,
) -> dict:
    icon_index = build_existing_icon_index(icons_dir)
    by_league: dict[str, list[dict]] = {}
    target_leagues = [lg for lg in leagues if not lg.lower().startswith("hardcore ")][:4] or ["Conquerors of Wraeclast"]

    for league in target_leagues:
        encoded_league = urllib.parse.quote(league, safe="")
        collected: list[dict] = []
        for ex_type in POE_NINJA_TYPES:
            url = f"{POE_NINJA_BASE_URL}?league={encoded_league}&type={ex_type}"
            try:
                raw = http_get_bytes(url, max_retries=2, timeout=15)
                dto = json.loads(raw.decode("utf-8"))
            except Exception:
                continue
            for item in dto.get("items", []):
                name = (item.get("name") or "").strip()
                img = (item.get("image") or "").strip()
                if not name and not img:
                    continue
                local_img = resolve_or_mirror_icon(img, icons_dir, icon_index, mirror_missing_icons)
                collected.append(
                    {
                        "id": (item.get("id") or "").strip(),
                        "name": name,
                        "image": local_img,
                        "category": (item.get("category") or ex_type).strip(),
                        "detailsId": (item.get("detailsId") or "").strip(),
                    }
                )
            time.sleep(0.08)
        if collected:
            by_league[league] = collected

    return {
        "generatedAt": int(time.time()),
        "byLeague": by_league,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Update static PoE 2 market snapshots for GitHub Pages.")
    parser.add_argument(
        "--data-dir",
        type=Path,
        default=Path("src/wasmJsMain/resources/data"),
        help="Target directory for manifest.json, hours/<ts>.json, and poe_ninja_catalog.json",
    )
    parser.add_argument(
        "--icons-dir",
        type=Path,
        default=Path("src/wasmJsMain/resources/icons"),
        help="Directory containing bundled item icons",
    )
    parser.add_argument(
        "--hours",
        type=int,
        default=72,
        help="Number of trailing completed UTC hours to keep (default: 72)",
    )
    parser.add_argument(
        "--max-fetch",
        type=int,
        default=72,
        help="Maximum number of missing hours to download in one run (default: 72)",
    )
    parser.add_argument(
        "--skip-poe-ninja",
        action="store_true",
        help="Skip refreshing poe_ninja_catalog.json",
    )
    parser.add_argument(
        "--mirror-missing-icons",
        action="store_true",
        help="Download missing poe.ninja item icons into --icons-dir",
    )
    args = parser.parse_args()

    data_dir: Path = args.data_dir
    hours_dir = data_dir / "hours"
    hours_dir.mkdir(parents=True, exist_ok=True)

    latest_hour = latest_completed_utc_hour()
    keep_hours = max(1, min(args.hours, 168))
    earliest_hour = latest_hour - (keep_hours - 1) * SECONDS_PER_HOUR
    desired_timestamps = list(range(earliest_hour, latest_hour + 1, SECONDS_PER_HOUR))

    # Удаляем устаревшие часовые файлы за пределами скользящего окна
    for existing_file in hours_dir.glob("*.json"):
        if existing_file.stem.isdigit():
            ts = int(existing_file.stem)
            if ts < earliest_hour:
                existing_file.unlink(missing_ok=True)

    # Скачиваем недостающие часы, начиная с самых свежих
    missing_desc = [ts for ts in reversed(desired_timestamps) if not (hours_dir / f"{ts}.json").exists()]
    to_fetch = list(reversed(missing_desc[: max(1, args.max_fetch)]))

    print(f"Latest completed UTC hour: {latest_hour} (missing {len(missing_desc)}/{len(desired_timestamps)}, fetching {len(to_fetch)})")

    for idx, ts in enumerate(to_fetch, start=1):
        url = f"{GGG_BASE_URL}/{ts}"
        try:
            raw_bytes = http_get_bytes(url)
            raw_dto = json.loads(raw_bytes.decode("utf-8"))
            compact_dto, _ = compress_ggg_hour(ts, raw_dto)
            if compact_dto["entries"]:
                out_path = hours_dir / f"{ts}.json"
                out_path.write_text(json.dumps(compact_dto, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
                print(f"[{idx}/{len(to_fetch)}] Saved {ts}.json ({len(compact_dto['entries'])} markets)")
            else:
                print(f"[{idx}/{len(to_fetch)}] Skipped {ts} (0 markets returned)")
        except urllib.error.HTTPError as err:
            print(f"[{idx}/{len(to_fetch)}] HTTP {err.code} for {url}", file=sys.stderr)
        except Exception as err:
            print(f"[{idx}/{len(to_fetch)}] Error fetching {url}: {err}", file=sys.stderr)

        if idx < len(to_fetch):
            time.sleep(0.2)

    # Собираем итоговый список доступных часов и лиг
    available_timestamps: list[int] = []
    discovered_leagues: set[str] = set()
    for p in sorted(hours_dir.glob("*.json")):
        if not p.stem.isdigit():
            continue
        ts = int(p.stem)
        try:
            dto = json.loads(p.read_text("utf-8"))
            for lg in dto.get("leagues", []):
                if lg:
                    discovered_leagues.add(lg)
            available_timestamps.append(ts)
        except Exception:
            continue

    available_timestamps.sort()
    sorted_leagues = sorted(discovered_leagues) or ["Conquerors of Wraeclast"]

    manifest = {
        "generatedAt": int(time.time()),
        "latestTimestamp": available_timestamps[-1] if available_timestamps else 0,
        "timestamps": available_timestamps,
        "leagues": sorted_leagues,
    }
    (data_dir / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"Wrote manifest.json with {len(available_timestamps)} hours and leagues: {sorted_leagues}")

    if not args.skip_poe_ninja:
        catalog_path = data_dir / "poe_ninja_catalog.json"
        catalog = fetch_poe_ninja_catalog(
            leagues=sorted_leagues,
            icons_dir=args.icons_dir,
            mirror_missing_icons=args.mirror_missing_icons,
        )
        if catalog.get("byLeague") or not catalog_path.exists():
            catalog_path.write_text(
                json.dumps(catalog, ensure_ascii=False, separators=(",", ":")),
                encoding="utf-8",
            )
            print(f"Wrote poe_ninja_catalog.json ({len(catalog.get('byLeague', {}))} leagues)")

    return 0 if available_timestamps else 1


if __name__ == "__main__":
    raise SystemExit(main())
