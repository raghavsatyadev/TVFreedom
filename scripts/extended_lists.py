"""Build lists/extended.lst: additional tested TV models from man15h/tellyscope-devices (MIT).

Keeps lists/community.lst untouched (131 models) so existing tests stay stable; adds every
additional model from tellyscope-devices plus its extra OEM protected packages.

Run: python scripts/extended_lists.py
"""

import io
import json
import re
import urllib.request
import zipfile
from pathlib import Path

REPO = "man15h/tellyscope-devices"
COMMIT = "59406e5feb035f80a336a86799527ed2f4d02e15"
ZIP_URL = f"https://codeload.github.com/{REPO}/zip/{COMMIT}"
ROOT = Path(__file__).resolve().parent.parent
COMMUNITY = ROOT / "lists" / "community.lst"
OUT = ROOT / "lists" / "extended.lst"

NEVER = {
    "com.google.android.tvlauncher", "com.google.android.leanbacklauncher",
    "com.google.android.apps.tv.launcherx", "com.amazon.tv.launcher",
    "com.google.android.tungsten.setupwraith",
}


def existing_ids() -> set[str]:
    if not COMMUNITY.exists():
        return set()
    ids = set()
    for line in COMMUNITY.read_text("utf-8").splitlines():
        if line.startswith("@ "):
            ids.add(line[2:].split("|")[0].strip())
    return ids


def one_line(s: str, n: int = 70) -> str:
    return " ".join(s.replace("#", " ").replace("|", " ").split())[:n]


def map_category(title: str) -> str:
    t = title.lower()
    if any(k in t for k in ("ad", "promo", "sponsor", "recommend", "home banner")):
        return "ads"
    if any(k in t for k in ("track", "telemetr", "analytic", "metric", "consent", "log", "bug", "feedback")):
        return "tracking"
    if "demo" in t or "retail" in t or "shop" in t:
        return "demo"
    if any(k in t for k in ("stream", "preload", "bloat", "partner", "game", "shopping", "trial")):
        return "preloads"
    if any(k in t for k in ("launcher", "home screen")):
        return "home?"
    if any(k in t for k in ("voice", "assistant", "alexa", "speech")):
        return "voice?"
    if any(k in t for k in ("cast", "chromecast", "miracast", "airplay")):
        return "casting?"
    if any(k in t for k in ("update", "ota", "firmware")):
        return "updates?"
    if any(k in t for k in ("screensaver", "ambient", "backdrop")):
        return "screensaver?"
    if any(k in t for k in ("brand", "oem", "vendor", "samsung", "xiaomi", "sony", "tcl", "hisense", "philips", "amazon", "fire")):
        return "brand"
    return "other"


def infer_brand(dev_id: str, name: str, match: dict | None) -> str:
    if isinstance(match, dict):
        b = match.get("brand") or match.get("manufacturer")
        if isinstance(b, str) and b.strip():
            return b.strip()
        if isinstance(b, list) and b:
            return str(b[0]).strip()
    first = (name.split()[0] if name else dev_id.split("-")[0]).strip()
    return first or "Other"


def extract_list(match: dict | None, *keys: str) -> list[str]:
    if not isinstance(match, dict):
        return []
    out = []
    for k in keys:
        v = match.get(k)
        if isinstance(v, str) and v.strip():
            out.append(v.strip())
        elif isinstance(v, list):
            out.extend(str(x).strip() for x in v if str(x).strip())
    return list(dict.fromkeys(out))


def main():
    skip = existing_ids()
    with urllib.request.urlopen(ZIP_URL, timeout=60) as r:
        data = r.read()
    zf = zipfile.ZipFile(io.BytesIO(data))
    prefix = zf.namelist()[0].split("/")[0] + "/"

    index = json.loads(zf.read(prefix + "index.json").decode("utf-8"))
    protected_json = json.loads(zf.read(prefix + "lists/protected.json").decode("utf-8"))
    global_never = set(NEVER)
    for g in protected_json.get("groups", []):
        global_never.update(g.get("packages", {}).keys())

    out_lines = []
    added_models = 0
    added_rows = 0
    for entry in sorted(index.get("devices", []), key=lambda x: x["id"]):
        dev_id = entry["id"]
        if dev_id in skip:
            continue
        file_path = prefix + entry["file"]
        if file_path not in zf.namelist():
            continue
        doc = json.loads(zf.read(file_path).decode("utf-8"))
        match = entry.get("match") if isinstance(entry.get("match"), dict) else {}
        brand = infer_brand(dev_id, entry.get("name", ""), match)
        models = extract_list(match, "model", "models")
        devices = extract_list(match, "device", "devices")
        if not models and entry.get("name"):
            models = [entry["name"].replace("|", " ").replace(",", " ").strip()]
        sdk = entry.get("sdk") or (doc.get("tested") or {}).get("sdk")
        sdk_str = str(sdk) if isinstance(sdk, int) else ""

        doc_keep = {k["pkg"] if isinstance(k, dict) else str(k) for k in (doc.get("keep") or [])}
        keep = sorted(global_never | doc_keep | ({doc["launcher"]} if doc.get("launcher") else set()))
        rows = []
        seen = set()
        for grp in doc.get("groups", []):
            cat = map_category(grp.get("title", ""))
            for p in grp.get("packages", []):
                pkg = (p.get("pkg") if isinstance(p, dict) else str(p)).strip()
                if not pkg or pkg in seen or pkg in keep or not re.match(r"^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+$", pkg):
                    continue
                seen.add(pkg)
                note = one_line((p.get("note") or "") if isinstance(p, dict) else "")
                row = f"{cat} {pkg}"
                rows.append(f"{row:<56} # {note}" if note else row)
        if not rows:
            continue
        out_lines.append("@ " + "|".join([dev_id, brand, ",".join(models), ",".join(devices), sdk_str, "", ""]))
        out_lines.append("! " + " ".join(keep))
        out_lines.extend(rows)
        added_models += 1
        added_rows += len(rows)

    header = [
        "# Extended TV community debloat lists. Generated by scripts/extended_lists.py; do not edit.",
        f"# Source: github.com/{REPO} @ {COMMIT} (MIT, adapted from Gathin23/cleanyourtv).",
        "# @ id|brand|models|devices|sdkMin|sdkMax|fingerprintPrefix   ! never touch   <category>[?] pkg",
    ]
    OUT.write_text("\n".join(header + out_lines) + "\n", "utf-8", newline="\n")
    print(f"{OUT.name}: {added_models} extra models (+{len(skip)} base = {added_models + len(skip)} total), {added_rows} rows")


if __name__ == "__main__":
    main()
