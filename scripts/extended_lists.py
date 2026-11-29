"""Build lists/extended.lst: latest curated TV lists from Gathin23/cleanyourtv (MIT) + man15h/tellyscope-devices (MIT).

Keeps lists/community.lst untouched (131 models) so existing tests stay stable; adds every
newer model from Gathin23/cleanyourtv (522 models total across community.lst + extended.lst)
plus any additional non-overlapping models and OEM protected packages from tellyscope-devices.

Run: python scripts/extended_lists.py
"""

import io
import json
import re
import urllib.request
import zipfile
from pathlib import Path

CYT_REPO = "Gathin23/cleanyourtv"
CYT_COMMIT = "c8568fd4e41bbf9504ca1763273d8a218d657a83"
CYT_ZIP = f"https://codeload.github.com/{CYT_REPO}/zip/{CYT_COMMIT}"

TS_REPO = "man15h/tellyscope-devices"
TS_COMMIT = "59406e5feb035f80a336a86799527ed2f4d02e15"
TS_ZIP = f"https://codeload.github.com/{TS_REPO}/zip/{TS_COMMIT}"

ROOT = Path(__file__).resolve().parent.parent
COMMUNITY = ROOT / "lists" / "community.lst"
OUT = ROOT / "lists" / "extended.lst"

PKG_LINE = re.compile(r"^\s*([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)\s*(?:#\s?(.*))?$")
PKG_TOKEN = re.compile(r"\b([a-z][a-z0-9_]*(?:\.[a-z0-9_]+){2,})\b")
FINGERPRINT_RX = re.compile(r"([A-Za-z0-9_-]+)/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+):(\d+)")
SDK_RX = re.compile(r"\bSDK\s*(\d{2})\b", re.IGNORECASE)
DECOR = re.compile(r"^[-=*\s]+|[-=*\s]+$")

NEVER = {
    "com.google.android.tvlauncher", "com.google.android.leanbacklauncher",
    "com.google.android.apps.tv.launcherx", "com.amazon.tv.launcher",
    "com.google.android.tungsten.setupwraith",
}


def existing_ids() -> set[str]:
    if not COMMUNITY.exists():
        return set()
    return {l[2:].split("|")[0].strip() for l in COMMUNITY.read_text("utf-8").splitlines() if l.startswith("@ ")}


def one_line(s: str, n: int = 70) -> str:
    return " ".join(s.replace("#", " ").replace("|", " ").split())[:n]


def map_category(title: str) -> str:
    t = title.lower()
    if any(k in t for k in ("ad", "promo", "sponsor", "recommend", "home banner", "commercial")):
        return "ads"
    if any(k in t for k in ("track", "telemetr", "analytic", "metric", "consent", "log", "bug", "feedback", "diagnos", "crash")):
        return "tracking"
    if any(k in t for k in ("demo", "retail", "shop", "signage", "store")):
        return "demo"
    if any(k in t for k in ("stream", "preload", "bloat", "partner", "game", "shopping", "trial", "optional", "by choice")):
        return "preloads"
    if any(k in t for k in ("launcher", "home screen")):
        return "home?"
    if any(k in t for k in ("voice", "assistant", "alexa", "speech", "talkback", "accessib")):
        return "voice?"
    if any(k in t for k in ("cast", "chromecast", "miracast", "airplay")):
        return "casting?"
    if any(k in t for k in ("update", "ota", "firmware")):
        return "updates?"
    if any(k in t for k in ("screensaver", "ambient", "backdrop")):
        return "screensaver?"
    if any(k in t for k in ("brand", "oem", "vendor", "samsung", "xiaomi", "sony", "tcl", "hisense", "philips", "amazon", "fire", "xiaomi", "miui", "sharp", "toshiba", "panasonic", "acer", "haier", "oneplus", "realme")):
        return "brand"
    return "other"


def infer_brand(dev_id: str, name: str, match: dict | None) -> str:
    if isinstance(match, dict):
        b = match.get("brand") or match.get("manufacturer")
        if isinstance(b, str) and b.strip():
            return b.strip()
        if isinstance(b, list) and b:
            return str(b[0]).strip()
    return (name.split()[0] if name else dev_id.split("-")[0]).strip() or "Other"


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


def parse_cleanyourtv_debloat(text: str):
    """Parse cleanyourtv examples/<folder>/debloat.txt -> (groups, keep_pkgs, fp_brand, fp_device, fp_prefix, sdk)."""
    groups, block, in_pkgs = [], [], False
    keep = set()
    in_kept = False
    fp_brand, fp_device, fp_prefix, sdk = "", "", "", ""
    for raw in text.splitlines():
        line = raw.rstrip("\r")
        if not fp_prefix:
            fm = FINGERPRINT_RX.search(line)
            if fm:
                fp_brand, prod, fp_device = fm.group(1), fm.group(2), fm.group(3)
                fp_prefix = f"{fp_brand}/{prod}/{fp_device}"
        if not sdk:
            sm = SDK_RX.search(line)
            if sm:
                sdk = sm.group(1)
        if not line.strip():
            block, in_pkgs, in_kept = [], False, False
            continue
        if line.lstrip().startswith("#"):
            c = line.lstrip().removeprefix("#").strip()
            cl = c.lower()
            if "kept on purpose" in cl or "do not disable" in cl or "never disable" in cl:
                in_kept = True
            if in_kept or "stock launcher:" in cl:
                keep.update(PKG_TOKEN.findall(c))
            if in_pkgs and line[0] in " \t":
                pkg, note = groups[-1][1][-1]
                if c:
                    groups[-1][1][-1] = (pkg, f"{note} {c}".strip())
                continue
            if in_pkgs:
                in_pkgs, block = False, []
            block.append(c)
            continue
        in_kept = False
        m = PKG_LINE.match(line)
        if not m:
            continue
        if not in_pkgs:
            heading = next((DECOR.sub("", b) for b in block if DECOR.sub("", b)), "")
            groups.append((heading, []))
            block, in_pkgs = [], True
        groups[-1][1].append((m.group(1), (m.group(2) or "").strip()))
    return groups, keep, fp_brand, fp_device, fp_prefix, sdk


def load_tellyscope_protected() -> tuple[zipfile.ZipFile, str, set[str]]:
    with urllib.request.urlopen(TS_ZIP, timeout=90) as r:
        zf = zipfile.ZipFile(io.BytesIO(r.read()))
    prefix = zf.namelist()[0].split("/")[0] + "/"
    protected = json.loads(zf.read(prefix + "lists/protected.json").decode("utf-8"))
    global_never = set(NEVER)
    for g in protected.get("groups", []):
        global_never.update(g.get("packages", {}).keys())
    return zf, prefix, global_never


def collect_cleanyourtv(seen_ids: set[str], global_never: set[str]) -> tuple[list[str], int, int]:
    with urllib.request.urlopen(CYT_ZIP, timeout=90) as r:
        zf = zipfile.ZipFile(io.BytesIO(r.read()))
    prefix = zf.namelist()[0].split("/")[0] + "/"
    folders = sorted({
        n[len(prefix) + len("examples/"):].split("/")[0]
        for n in zf.namelist()
        if n.startswith(prefix + "examples/") and n.endswith("/debloat.txt")
    })
    out_lines, models_added, rows_added = [], 0, 0
    for folder in folders:
        if folder in seen_ids:
            continue
        debloat = zf.read(f"{prefix}examples/{folder}/debloat.txt").decode("utf-8", errors="replace")
        tv_meta = {}
        tv_path = f"{prefix}examples/{folder}/tv.json"
        if tv_path in zf.namelist():
            try:
                tv_meta = json.loads(zf.read(tv_path).decode("utf-8", errors="replace"))
            except Exception:
                tv_meta = {}
        groups, local_keep, fp_brand, fp_device, fp_prefix, sdk = parse_cleanyourtv_debloat(debloat)
        brand = (tv_meta.get("brand") or fp_brand or folder.split("-")[0]).strip()
        tv_name = (tv_meta.get("tv") or "").split("(")[0].replace("|", " ").replace(",", " ").strip()
        models = [m for m in [tv_name] if m]
        devices = [d for d in [fp_device] if d]
        keep = sorted(global_never | local_keep)
        rows, pkg_seen = [], set()
        for heading, entries in groups:
            cat = map_category(heading)
            for pkg, note in entries:
                if pkg in pkg_seen or pkg in keep:
                    continue
                pkg_seen.add(pkg)
                n = one_line(note)
                row = f"{cat} {pkg}"
                rows.append(f"{row:<56} # {n}" if n else row)
        if not rows:
            continue
        seen_ids.add(folder)
        out_lines.append("@ " + "|".join([folder, brand, ",".join(models), ",".join(devices), sdk, "", fp_prefix]))
        out_lines.append("! " + " ".join(keep))
        out_lines.extend(rows)
        models_added += 1
        rows_added += len(rows)
    return out_lines, models_added, rows_added


def collect_tellyscope(zf: zipfile.ZipFile, prefix: str, seen_ids: set[str], global_never: set[str]) -> tuple[list[str], int, int]:
    index = json.loads(zf.read(prefix + "index.json").decode("utf-8"))
    out_lines, models_added, rows_added = [], 0, 0
    for entry in sorted(index.get("devices", []), key=lambda x: x["id"]):
        dev_id = entry["id"]
        if dev_id in seen_ids:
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
        rows, pkg_seen = [], set()
        for grp in doc.get("groups", []):
            cat = map_category(grp.get("title", ""))
            for p in grp.get("packages", []):
                pkg = (p.get("pkg") if isinstance(p, dict) else str(p)).strip()
                if not pkg or pkg in pkg_seen or pkg in keep or not re.match(r"^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+$", pkg):
                    continue
                pkg_seen.add(pkg)
                note = one_line((p.get("note") or "") if isinstance(p, dict) else "")
                row = f"{cat} {pkg}"
                rows.append(f"{row:<56} # {note}" if note else row)
        if not rows:
            continue
        seen_ids.add(dev_id)
        out_lines.append("@ " + "|".join([dev_id, brand, ",".join(models), ",".join(devices), sdk_str, "", ""]))
        out_lines.append("! " + " ".join(keep))
        out_lines.extend(rows)
        models_added += 1
        rows_added += len(rows)
    return out_lines, models_added, rows_added


def main():
    seen = existing_ids()
    base_count = len(seen)
    ts_zf, ts_prefix, global_never = load_tellyscope_protected()
    cyt_lines, cyt_m, cyt_r = collect_cleanyourtv(seen, global_never)
    ts_lines, ts_m, ts_r = collect_tellyscope(ts_zf, ts_prefix, seen, global_never)
    header = [
        "# Extended TV community debloat lists. Generated by scripts/extended_lists.py; do not edit.",
        f"# Sources: github.com/{CYT_REPO} @ {CYT_COMMIT} (MIT) and github.com/{TS_REPO} @ {TS_COMMIT} (MIT).",
        "# @ id|brand|models|devices|sdkMin|sdkMax|fingerprintPrefix   ! never touch   <category>[?] pkg",
    ]
    OUT.write_text("\n".join(header + cyt_lines + ts_lines) + "\n", "utf-8", newline="\n")
    total = base_count + cyt_m + ts_m
    print(f"{OUT.name}: +{cyt_m} from cleanyourtv ({cyt_r} rows), +{ts_m} extra from tellyscope-devices ({ts_r} rows) -> {total} total models")


if __name__ == "__main__":
    main()
