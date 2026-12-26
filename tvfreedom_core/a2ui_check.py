"""Validate A2UI v1.0 layout payloads before pushing them to TVFreedom Home.

Matches the rules of A2uiCodec.parse in tvfreedom-android (A2ui.kt) plus size,
nesting-depth, and strict JSON checks (no NaN/Infinity).
"""

from __future__ import annotations

import json
import re
from typing import Any

MAX_BYTES = 262_144
MAX_DEPTH = 64

COMPONENTS = frozenset({
    "Column", "Row", "Card", "Spacer", "StatusBar", "ClockHero",
    "FocusSpotlight", "ContinueWatching", "NowPlaying", "AppGrid",
    "Text", "Badge", "Divider", "QuickActions",
})
BACKDROPS = frozenset({
    "aurora", "aurora_live", "spotlight", "mesh", "horizon", "cinema",
    "sunset", "ocean", "forest", "graphite", "grid", "bicolor", "halo",
    "midnight", "terracotta", "ultraviolet", "periwinkle",
    "minimal", "oled", "wallpaper",
})
THEME_MODES = frozenset({"auto", "dark", "light"})
WALLPAPER_MODES = frozenset({"none", "custom"})
SURFACES = frozenset({"glass", "elevated", "outline", "flat"})
DENSITIES = frozenset({"airy", "balanced", "compact"})
GRID_MODES = frozenset({"dock", "wall", "banner", "rail", "vrail", "list"})
TILE_STYLES = frozenset({"glass", "color", "banner", "tinted", "minimal"})
TILE_SHAPES = frozenset({"squircle", "rounded", "sharp", "circle", "flower", "mixed"})
LABEL_MODES = frozenset({"always", "focus", "off"})

_HEX_RE = re.compile(r"^#[0-9A-Fa-f]{6}$")


class A2uiError(ValueError):
    """Raised when an A2UI payload fails validation."""


def _reject_constant(val: str) -> Any:
    raise A2uiError(f"JSON constant {val!r} is not allowed")


def _check_depth(obj: Any) -> None:
    stack: list[tuple[Any, int]] = [(obj, 1)]
    while stack:
        cur, depth = stack.pop()
        if depth > MAX_DEPTH:
            raise A2uiError(f"JSON nesting exceeds maximum depth of {MAX_DEPTH}")
        if isinstance(cur, dict):
            for v in cur.values():
                if isinstance(v, (dict, list)):
                    stack.append((v, depth + 1))
        elif isinstance(cur, list):
            for v in cur:
                if isinstance(v, (dict, list)):
                    stack.append((v, depth + 1))


def _str_or_none(obj: dict[str, Any], key: str) -> str | None:
    v = obj.get(key)
    if isinstance(v, str):
        s = v.strip()
        return s if s else None
    return None


def _check_optional_hex(theme: dict[str, Any], key: str) -> None:
    v = _str_or_none(theme, key) or ""
    if v and not _HEX_RE.match(v):
        raise A2uiError(f'theme.{key} must be "" or #RRGGBB')


def _validate_theme(theme: dict[str, Any]) -> None:
    backdrop = (_str_or_none(theme, "backdrop") or "aurora").lower()
    if backdrop not in BACKDROPS:
        raise A2uiError(f"theme.backdrop must be one of {', '.join(sorted(BACKDROPS))}")
    for k in ("accent", "bgColor", "surfaceColor", "textColor", "secondaryTextColor"):
        _check_optional_hex(theme, k)
    mode = (_str_or_none(theme, "themeMode") or "auto").lower()
    if mode not in THEME_MODES:
        raise A2uiError("theme.themeMode must be auto, dark or light")
    wp = (_str_or_none(theme, "wallpaperMode") or "none").lower()
    if wp not in WALLPAPER_MODES:
        raise A2uiError("theme.wallpaperMode must be none or custom")
    surface = (_str_or_none(theme, "surfaceStyle") or "glass").lower()
    if surface not in SURFACES:
        raise A2uiError(f"theme.surfaceStyle must be one of {', '.join(sorted(SURFACES))}")
    density = (_str_or_none(theme, "density") or "balanced").lower()
    if density not in DENSITIES:
        raise A2uiError(f"theme.density must be one of {', '.join(sorted(DENSITIES))}")


def _validate_app_grid(cid: str, comp: dict[str, Any]) -> None:
    mode = (_str_or_none(comp, "mode") or "dock").lower()
    if mode not in GRID_MODES:
        raise A2uiError(f"{cid}.mode must be one of {', '.join(sorted(GRID_MODES))}")
    default_style = "banner" if mode == "banner" else "glass"
    style = (_str_or_none(comp, "tileStyle") or default_style).lower()
    if style not in TILE_STYLES:
        raise A2uiError(f"{cid}.tileStyle must be one of {', '.join(sorted(TILE_STYLES))}")
    shape = (_str_or_none(comp, "shape") or "squircle").lower()
    if shape not in TILE_SHAPES:
        raise A2uiError(f"{cid}.shape must be one of {', '.join(sorted(TILE_SHAPES))}")
    labels = (_str_or_none(comp, "labels") or "always").lower()
    if labels not in LABEL_MODES:
        raise A2uiError(f"{cid}.labels must be one of {', '.join(sorted(LABEL_MODES))}")


def _collect_components(arr: Any, comp_map: dict[str, dict[str, Any]]) -> None:
    if not isinstance(arr, list):
        raise A2uiError("components must be a JSON array")
    for el in arr:
        if not isinstance(el, dict):
            raise A2uiError("each component must be a JSON object")
        cid = _str_or_none(el, "id")
        if not cid:
            raise A2uiError('component missing string "id"')
        ctype = _str_or_none(el, "component")
        if not ctype:
            raise A2uiError(f'component "{cid}" missing "component" type')
        if ctype not in COMPONENTS:
            raise A2uiError(f'unknown component "{ctype}" on "{cid}"')
        if ctype == "AppGrid":
            _validate_app_grid(cid, el)
        comp_map[cid] = el


def _reachable(root_id: str, comp_map: dict[str, dict[str, Any]]) -> set[str]:
    seen: set[str] = set()
    stack = [root_id]
    while stack:
        cur = stack.pop()
        if cur in seen:
            continue
        seen.add(cur)
        node = comp_map.get(cur)
        if not node:
            continue
        children = node.get("children")
        if isinstance(children, list):
            for ch in children:
                if isinstance(ch, str) and ch.strip():
                    stack.append(ch.strip())
        child = node.get("child")
        if isinstance(child, str) and child.strip():
            stack.append(child.strip())
    return seen


def validate_a2ui(raw: bytes | str) -> bytes:
    """Validate an A2UI v1.0 JSON payload and return clean UTF-8 bytes without BOM."""
    if isinstance(raw, bytes):
        try:
            text = raw.decode("utf-8-sig")
        except UnicodeDecodeError as exc:
            raise A2uiError(f"payload is not valid UTF-8: {exc}") from exc
    else:
        text = raw.lstrip("\ufeff")

    clean_bytes = text.encode("utf-8")
    if len(clean_bytes) > MAX_BYTES:
        raise A2uiError(f"payload exceeds {MAX_BYTES} bytes ({len(clean_bytes)} bytes)")
    if not text.strip():
        raise A2uiError("empty payload")

    try:
        parsed = json.loads(text, parse_constant=_reject_constant)
    except A2uiError:
        raise
    except RecursionError as exc:
        raise A2uiError(f"JSON nesting exceeds maximum depth of {MAX_DEPTH}") from exc
    except json.JSONDecodeError as exc:
        raise A2uiError(f"not valid JSON: {exc.msg} (line {exc.lineno}, col {exc.colno})") from exc
    except ValueError as exc:
        raise A2uiError(f"not valid JSON: {exc}") from exc

    _check_depth(parsed)

    if isinstance(parsed, dict):
        msgs = [parsed]
    elif isinstance(parsed, list):
        msgs = [m for m in parsed if isinstance(m, dict)]
    else:
        raise A2uiError("A2UI payload must be a JSON object or array of messages")

    if not msgs:
        raise A2uiError("empty A2UI message list")

    root_id = "root"
    comp_map: dict[str, dict[str, Any]] = {}

    for msg in msgs:
        cs = msg.get("createSurface")
        if isinstance(cs, dict):
            root_id = _str_or_none(cs, "root") or root_id
            theme = cs.get("theme")
            if isinstance(theme, dict):
                _validate_theme(theme)
            if "components" in cs:
                _collect_components(cs["components"], comp_map)
        uc = msg.get("updateComponents")
        if isinstance(uc, dict):
            root_id = _str_or_none(uc, "root") or root_id
            if "components" in uc:
                _collect_components(uc["components"], comp_map)

    if not comp_map:
        raise A2uiError("updateComponents.components must include at least root and AppGrid")
    if root_id not in comp_map:
        raise A2uiError(f'root component "{root_id}" is missing from components')

    reach = _reachable(root_id, comp_map)
    if not any(comp_map.get(cid, {}).get("component") == "AppGrid" for cid in reach):
        raise A2uiError(f'component tree from "{root_id}" must include an AppGrid')

    return clean_bytes
