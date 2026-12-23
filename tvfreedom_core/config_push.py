"""Push A2UI JSON, logo, wallpaper, or marker files to TVFreedom Home over adb
(`content write`), with read-back verification, rollback, Home restart, and screenshot capture."""

from __future__ import annotations

import datetime
import os
import subprocess
import time
from typing import Sequence

LAUNCHER = "io.github.raghavsatyadev.tvfreedom.home"
BASE_URI = f"content://{LAUNCHER}.logo"
VALID_ENDPOINTS = frozenset({"logo", "a2ui", "wallpaper", "marker"})

_PNG_SIG = b"\x89PNG\r\n\x1a\n"
_READBACK_TRIES = 8
_READBACK_SLEEP = 0.25


class PushError(RuntimeError):
    """User-facing ADB push/read/capture failure (never includes raw command lines)."""


def _adb_base(adb_bin: str | Sequence[str]) -> list[str]:
    if isinstance(adb_bin, str):
        return [adb_bin]
    return list(adb_bin)


def _run_adb(
    adb_bin: str | Sequence[str],
    serial: str,
    args: Sequence[str],
    *,
    input_bytes: bytes | None = None,
    timeout: float = 60,
) -> subprocess.CompletedProcess[bytes]:
    cmd = [*_adb_base(adb_bin), "-s", serial, *args]
    try:
        return subprocess.run(cmd, input=input_bytes, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=timeout)
    except FileNotFoundError as exc:
        raise PushError("adb executable not found on PATH") from exc
    except subprocess.TimeoutExpired as exc:
        raise PushError(f"ADB timed out after {int(timeout)}s") from exc
    except OSError as exc:
        raise PushError(f"Could not start adb: {exc.strerror or exc}") from exc


def _combined_text(proc: subprocess.CompletedProcess[bytes]) -> str:
    out = proc.stdout.decode("utf-8", errors="replace").strip()
    err = proc.stderr.decode("utf-8", errors="replace").strip()
    if out and err:
        return f"{out}\n{err}"
    return out or err


def _has_provider_error(text: str) -> bool:
    low = text.lower()
    return "error" in low or "exception" in low or "permission denial" in low


def ensure_launcher_installed(serial: str, adb_bin: str | Sequence[str] = "adb") -> None:
    """Verify TVFreedom Home is installed before touching its ContentProvider."""
    proc = _run_adb(adb_bin, serial, ["shell", "pm", "path", LAUNCHER], timeout=15)
    out = proc.stdout.decode("utf-8", errors="replace")
    if proc.returncode != 0 or "package:" not in out:
        raise PushError("Install TVFreedom Home first")


def read_bytes(serial: str, endpoint: str, adb_bin: str | Sequence[str] = "adb") -> bytes | None:
    """Read an endpoint from TVFreedom Home. Returns None when no file exists; raises on real errors."""
    if endpoint not in VALID_ENDPOINTS:
        raise ValueError(f"Unsupported endpoint: {endpoint}")
    uri = f"{BASE_URI}/{endpoint}"
    proc = _run_adb(adb_bin, serial, ["exec-out", "content", "read", "--uri", uri], timeout=30)
    err_text = proc.stderr.decode("utf-8", errors="replace").strip()
    out_text = proc.stdout.decode("utf-8", errors="replace").strip() if len(proc.stdout) < 4096 else ""
    if out_text.startswith(("{", "[")):
        if proc.returncode != 0:
            raise PushError(err_text or f"Could not read {endpoint} from TV")
        return proc.stdout

    combined = f"{out_text}\n{err_text}".strip()
    low = combined.lower()

    if "filenotfoundexception" in low or "no such file" in low or "enoent" in low:
        return None
    if proc.returncode != 0 or (len(proc.stdout) == 0 and _has_provider_error(err_text)) or _has_provider_error(out_text):
        raise PushError(combined or f"Could not read {endpoint} from TV")
    if not proc.stdout:
        return None
    return proc.stdout


def delete_endpoint(serial: str, endpoint: str, adb_bin: str | Sequence[str] = "adb") -> None:
    """Delete an endpoint from TVFreedom Home."""
    if endpoint not in VALID_ENDPOINTS:
        raise ValueError(f"Unsupported endpoint: {endpoint}")
    uri = f"{BASE_URI}/{endpoint}"
    proc = _run_adb(adb_bin, serial, ["shell", "content", "delete", "--uri", uri], timeout=30)
    msg = _combined_text(proc)
    if proc.returncode != 0 or _has_provider_error(msg):
        raise PushError(msg or f"Could not delete {endpoint}")


def push_bytes(serial: str, endpoint: str, payload: bytes, adb_bin: str | Sequence[str] = "adb") -> str:
    """Write [payload] to TVFreedom Home's Shell-UID-gated ContentProvider via stdin."""
    if endpoint not in VALID_ENDPOINTS:
        raise ValueError(f"Unsupported endpoint: {endpoint}")
    uri = f"{BASE_URI}/{endpoint}"
    proc = _run_adb(
        adb_bin,
        serial,
        ["shell", f"head -c {len(payload)} | content write --uri {uri}"],
        input_bytes=payload,
        timeout=60,
    )
    msg = _combined_text(proc)
    if proc.returncode != 0 or _has_provider_error(msg):
        raise PushError(msg or "push failed")
    return msg or "ok"


def _save_backup(old_bytes: bytes, backup_dir: str | None) -> str:
    root = backup_dir or os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "backup")
    os.makedirs(root, exist_ok=True)
    stamp = datetime.datetime.now().strftime("%Y%m%d-%H%M%S")
    path = os.path.join(root, f"a2ui-backup-{stamp}.json")
    with open(path, "wb") as fh:
        fh.write(old_bytes)
    return path


def push_a2ui_safe(
    serial: str,
    payload: bytes,
    adb_bin: str | Sequence[str] = "adb",
    *,
    backup_dir: str | None = None,
) -> str:
    """Push A2UI JSON with pre-check, read-back verification, and automatic rollback on mismatch."""
    ensure_launcher_installed(serial, adb_bin=adb_bin)
    old_bytes = read_bytes(serial, "a2ui", adb_bin=adb_bin)

    write_err: str | None = None
    try:
        push_bytes(serial, "a2ui", payload, adb_bin=adb_bin)
    except PushError as exc:
        write_err = str(exc)

    if write_err is None:
        # Poll briefly because LogoProvider validates and atomically renames on close.
        for i in range(_READBACK_TRIES):
            try:
                got = read_bytes(serial, "a2ui", adb_bin=adb_bin)
            except PushError:
                got = None
            if got == payload:
                return "ok"
            if i + 1 < _READBACK_TRIES:
                time.sleep(_READBACK_SLEEP)
        write_err = "TV read-back did not match pushed layout"

    # Roll back to previous layout (or delete if none existed).
    if old_bytes is None:
        try:
            delete_endpoint(serial, "a2ui", adb_bin=adb_bin)
            raise PushError(f"Push failed ({write_err}); cleared partial layout on TV")
        except PushError as rex:
            if "cleared partial layout" in str(rex):
                raise
            raise PushError(f"Push failed ({write_err}); could not clear partial layout ({rex})") from rex

    try:
        push_bytes(serial, "a2ui", old_bytes, adb_bin=adb_bin)
        restored = False
        for i in range(_READBACK_TRIES):
            try:
                if read_bytes(serial, "a2ui", adb_bin=adb_bin) == old_bytes:
                    restored = True
                    break
            except PushError:
                pass
            if i + 1 < _READBACK_TRIES:
                time.sleep(_READBACK_SLEEP)
        if restored:
            raise PushError(f"Push failed ({write_err}); restored previous layout on TV")
        saved = _save_backup(old_bytes, backup_dir)
        raise PushError(f"Push failed ({write_err}); restore could not be verified — previous layout saved to {saved}")
    except PushError as rex:
        if "restored previous layout" in str(rex) or "previous layout saved to" in str(rex):
            raise
        saved = _save_backup(old_bytes, backup_dir)
        raise PushError(f"Push failed ({write_err}); restore failed ({rex}) — previous layout saved to {saved}") from rex


def show_on_tv(serial: str, adb_bin: str | Sequence[str] = "adb", wait_s: float = 1.5) -> None:
    """Restart TVFreedom Home so it mounts the newly pushed A2UI layout."""
    _run_adb(adb_bin, serial, ["shell", "am", "force-stop", LAUNCHER], timeout=15)
    proc = _run_adb(adb_bin, serial, ["shell", "am", "start", "-n", f"{LAUNCHER}/.MainActivity"], timeout=15)
    msg = _combined_text(proc)
    if proc.returncode != 0 or _has_provider_error(msg):
        raise PushError(msg or "Could not start TVFreedom Home")
    if wait_s > 0:
        time.sleep(wait_s)


def capture_screenshot(serial: str, adb_bin: str | Sequence[str] = "adb") -> bytes:
    """Capture a PNG screenshot from the TV, stripping any vendor preamble before the PNG header."""
    proc = _run_adb(adb_bin, serial, ["exec-out", "screencap", "-p"], timeout=30)
    idx = proc.stdout.find(_PNG_SIG)
    if proc.returncode == 0 and idx >= 0:
        return proc.stdout[idx:]
    err = _combined_text(proc)
    raise PushError(err or "Screenshot unavailable")
