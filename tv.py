#!/usr/bin/env python3
"""Back up, debloat and restore the Mi TV over adb. One adb call per package (chained pm stops early).

python tv.py backup <name>     snapshot packages, props, settings, home, IME, memory, screenshot
python tv.py apply <list>      run a list (lines: "disable <pkg>" or "uninstall <pkg>", # comments)
python tv.py restore <list>    undo a list: enable disabled packages, reinstall-existing uninstalled ones
python tv.py mem               free/available RAM in MB
python tv.py shot <file.png>   screenshot from the TV

TV_HOST picks the TV (ip:port). Without it, the first line of tv_host.txt next to this file (not in git).
"""
import datetime
import os
import re
import shlex
import subprocess
import sys
import time



def _default_host():
    try:
        with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "tv_host.txt"), encoding="utf-8") as fh:
            return fh.readline().strip()
    except OSError:
        return ""


HOST = os.environ.get("TV_HOST") or _default_host()


def split_cmd(s, windows=os.name == "nt"):
    """shlex.split that keeps Windows backslash paths (C:\\Program Files\\...) intact."""
    if not windows:
        return shlex.split(s)
    words = shlex.split(s, posix=False)
    return [w[1:-1] if len(w) > 1 and w[0] == w[-1] and w[0] in "\"'" else w for w in words]


ADB = split_cmd(os.environ.get("ADB", "adb"))  # override for tests (fake adb)
ROOT = os.path.dirname(os.path.abspath(__file__))


def adb(*args, binary=False):
    r = subprocess.run([*ADB, "-s", HOST, *args], capture_output=True, timeout=120)
    return r.stdout if binary else (r.stdout + r.stderr).decode("utf-8", "replace").strip()


def adb_checked(*args):
    r = subprocess.run([*ADB, "-s", HOST, *args], capture_output=True, timeout=120)
    out = (r.stdout + r.stderr).decode("utf-8", "replace").strip()
    if r.returncode != 0:
        raise RuntimeError(out or f"adb exited {r.returncode}")
    return out


def valid_package_list(text, allow_empty=False):
    lines = [l.strip() for l in text.splitlines() if l.strip()]
    if any(not l.startswith("package:") for l in lines):
        return False
    return allow_empty or bool(lines)


def ensure():
    """The TV drops adb in standby: reconnect, wake it, and stop if it is still unreachable."""
    if not HOST:
        sys.exit("Set TV_HOST=ip:port, or put the TV's ip:port in tv_host.txt next to tv.py.")
    for _ in range(3):
        try:
            subprocess.run([*ADB, "disconnect", HOST], capture_output=True, timeout=15)
            subprocess.run([*ADB, "connect", HOST], capture_output=True, timeout=30)
            if adb("get-state") == "device":
                sh("input keyevent KEYCODE_WAKEUP")
                time.sleep(3)
                return
        except subprocess.TimeoutExpired:
            pass
        time.sleep(5)
    sys.exit(f"TV at {HOST} is not reachable over adb (is it on?)")


def sh(cmd):
    return adb("shell", cmd)


def mem():
    out = sh("cat /proc/meminfo")
    info = dict(re.findall(r"^(\w+):\s+(\d+) kB", out, re.M))
    if "MemTotal" not in info:
        return f"meminfo unavailable: {out[:200]}"
    mb = lambda k: int(info[k]) // 1024
    return f"total {mb('MemTotal')} MB, free {mb('MemFree')} MB, available {mb('MemAvailable')} MB"


_PKG_RE = re.compile(r"^[A-Za-z0-9._]+$")


def read_list(path):
    with open(path, encoding="utf-8") as fh:
        for line in fh:
            line = line.split("#", 1)[0].split()
            if len(line) == 2 and line[0] in ("disable", "uninstall"):
                if not _PKG_RE.match(line[1]):
                    raise RuntimeError(f"Invalid package name in {path}: {line[1]}")
                yield line[0], line[1]


def log(msg):
    os.makedirs(os.path.join(ROOT, "logs"), exist_ok=True)
    stamp = datetime.datetime.now().isoformat(timespec="seconds")
    with open(os.path.join(ROOT, "logs", "actions.log"), "a", encoding="utf-8") as f:
        f.write(f"{stamp} {msg}\n")
    print(msg)


def backup(name):
    files = {
        "packages-all.txt": "pm list packages -f",
        "packages-disabled.txt": "pm list packages -d",
        "packages-enabled.txt": "pm list packages -e",
        "packages-user.txt": "pm list packages -3",
        "getprop.txt": "getprop",
        "settings-global.txt": "settings list global",
        "settings-secure.txt": "settings list secure",
        "settings-system.txt": "settings list system",
        "home.txt": "cmd package resolve-activity --brief -a android.intent.action.MAIN"
                    " -c android.intent.category.HOME",
        "meminfo.txt": "dumpsys meminfo",
    }
    captured = {}
    try:
        for f, cmd in files.items():
            captured[f] = adb_checked("shell", cmd)
    except (RuntimeError, subprocess.TimeoutExpired, OSError):
        sys.exit("Backup failed. Nothing was changed.")
    if (not valid_package_list(captured["packages-all.txt"], allow_empty=False)
            or not valid_package_list(captured["packages-enabled.txt"], allow_empty=False)
            or not valid_package_list(captured["packages-disabled.txt"], allow_empty=True)):
        sys.exit("Backup failed. Nothing was changed.")
    stamp = datetime.datetime.now().strftime("%Y-%m-%d-%H%M%S")
    d = os.path.join(ROOT, "backup", f"{stamp}-{name}")
    n = 1
    while True:
        try:
            os.makedirs(d, exist_ok=False)
            break
        except FileExistsError:
            n += 1
            d = os.path.join(ROOT, "backup", f"{stamp}-{n}-{name}")
    for f, text in captured.items():
        with open(os.path.join(d, f), "w", encoding="utf-8") as fh:
            fh.write(text + "\n")
    with open(os.path.join(d, "mem.txt"), "w") as fh:
        fh.write(mem() + "\n")
    shot(os.path.join(d, "screen.png"))
    print(f"backup -> {d}\n{mem()}")
    return d


def apply(path):
    rows = list(read_list(path))
    ok_rows, failed_rows = [], []
    timed_out = False
    for action, pkg in rows:
        qpkg = shlex.quote(pkg)
        try:
            # system apps keep the APK on the system partition; user apps lose their data
            out = sh(f"pm disable-user --user 0 {qpkg}") if action == "disable" else sh(f"pm uninstall --user 0 {qpkg}")
        except subprocess.TimeoutExpired:
            log(f"{action} {pkg}: timed out")
            failed_rows.append((action, pkg))
            timed_out = True
            print(f"\nTV timed out while changing {pkg}. Stopped early ({len(ok_rows)} changed).")
            print(f"To undo what changed: python tvfreedom.py restore {HOST}")
            break
        log(f"{action} {pkg}: {out}")
        good = ("new state: disabled" in out.lower()) if action == "disable" else ("success" in out.lower())
        if good:
            ok_rows.append((action, pkg))
        else:
            failed_rows.append((action, pkg))
    if failed_rows:
        print(f"Failed ({len(failed_rows)}): {', '.join(p for _, p in failed_rows)}")
    if ok_rows and not timed_out:
        # Android saves enabled/disabled state lazily; a reboot within seconds loses all of it.
        print("waiting 30 s so the TV saves the new package state before any reboot")
        time.sleep(30)
    return ok_rows, failed_rows, timed_out


def restore(path):
    restored = 0
    failed = []
    for action, pkg in reversed(list(read_list(path))):
        qpkg = shlex.quote(pkg)
        try:
            if action == "disable":
                out = sh(f"pm enable {qpkg}")
                log(f"enable {pkg}: {out}")
                good = "new state: enabled" in out.lower() or "new state: default" in out.lower()
            else:
                out = sh(f"cmd package install-existing {qpkg}")
                good = "installed for user" in out
                if not good:  # fully removed: reinstall from Play Store
                    out += f" -> reinstall from Play Store: market://details?id={pkg}"
                log(f"reinstall {pkg}: {out}")
            if good:
                restored += 1
            else:
                failed.append(pkg)
        except subprocess.TimeoutExpired:
            log(f"restore {pkg}: timed out")
            failed.append(pkg)
    return restored, failed


def shot(path):
    data = adb("exec-out", "screencap", "-p", binary=True)
    start = data.find(bytes.fromhex("89504e47"))  # vendor screencap prints debug text before the PNG
    with open(path, "wb") as fh:
        fh.write(data[start:] if start >= 0 else data)


if __name__ == "__main__":
    cmd, *rest = sys.argv[1:] or ["-h"]
    if cmd in ("backup", "apply", "restore", "mem", "shot"):
        ensure()
    {"backup": backup, "apply": apply, "restore": restore, "shot": shot,
     "mem": lambda: print(mem())}.get(cmd, lambda *a: print(__doc__))(*rest)
