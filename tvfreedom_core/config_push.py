"""Push A2UI JSON, wallpaper, or config.json to TVFreedom Home over adb (`content write`),
with base64 chunked fallback for environments where binary stdin piping is unavailable."""

import base64
import subprocess

LAUNCHER = "io.github.raghavsatyadev.tvfreedom.home"
BASE_URI = f"content://{LAUNCHER}.logo"
VALID_ENDPOINTS = {"logo", "a2ui", "wallpaper", "marker", "config"}


def push_bytes(serial: str, endpoint: str, payload: bytes, adb_bin: str = "adb") -> str:
    """Write [payload] to TVFreedom Home's Shell-UID-gated ContentProvider."""
    if endpoint not in VALID_ENDPOINTS:
        raise ValueError(f"Unsupported endpoint: {endpoint}")
    uri = f"{BASE_URI}/{endpoint}"
    cmd = [adb_bin, "-s", serial, "shell", f"head -c {len(payload)} | content write --uri {uri}"]
    proc = subprocess.run(cmd, input=payload, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=60)
    if proc.returncode == 0:
        return proc.stdout.decode("utf-8", errors="replace").strip() or "ok"
    # Fallback: base64 decode on TV side when raw binary stdin fails.
    b64 = base64.b64encode(payload).decode("ascii")
    fallback = [adb_bin, "-s", serial, "shell", f"printf '%s' '{b64}' | base64 -d | content write --uri {uri}"]
    proc2 = subprocess.run(fallback, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=60)
    if proc2.returncode != 0:
        raise RuntimeError(proc2.stderr.decode("utf-8", errors="replace").strip() or "push failed")
    return proc2.stdout.decode("utf-8", errors="replace").strip() or "ok (base64)"
