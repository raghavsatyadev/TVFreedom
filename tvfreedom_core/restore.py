"""The reverse ("bloat") side: per phase from a list, or everything back to a saved backup.

Per phase reuses tv.restore (pm enable / cmd package install-existing). Everything diffs the TV
against a backup made by TVFreedom before its first change. A backup taken after an earlier debloat
can only undo what came after it; the repo's lists/ phases cover the earlier ones.
"""
import glob
import os
import re
import shlex
import time

import tv

from . import adbio, known


def _read_pkgs(path, with_paths=False, allow_empty=False):
    if not os.path.exists(path):
        raise RuntimeError(f"Backup file missing: {path}")
    with open(path, encoding="utf-8") as fh:
        text = fh.read()
    if not tv.valid_package_list(text, allow_empty=allow_empty):
        raise RuntimeError(f"Backup file is empty or damaged: {path}")
    if with_paths:
        pkgs = set(re.findall(r"^package:.+=([^=\s]+)\r?$", text, re.M))
    else:
        pkgs = {l[8:].strip() for l in text.splitlines() if l.startswith("package:")}
    if not pkgs and not allow_empty:
        raise RuntimeError(f"Backup file is empty or damaged: {path}")
    return pkgs


def backups(serial_or_model):
    """Backup dirs for this TV, newest first."""
    hits = [d for d in glob.glob(os.path.join(tv.ROOT, "backup", "*", ""))
            if serial_or_model in os.path.basename(os.path.dirname(d))]
    return sorted(hits, reverse=True)


def diff_to_backup(host, bdir):
    """What 'restore everything' would do: (to_enable, to_reinstall)."""
    then_all = _read_pkgs(os.path.join(bdir, "packages-all.txt"), with_paths=True, allow_empty=False)
    then_off = _read_pkgs(os.path.join(bdir, "packages-disabled.txt"), with_paths=False, allow_empty=True)
    now_all_raw = adbio.packages_raw(host, raise_on_timeout=True)
    now_off_raw = adbio.packages_raw(host, "-d", raise_on_timeout=True)
    if (not tv.valid_package_list(now_all_raw, allow_empty=False)
            or not tv.valid_package_list(now_off_raw, allow_empty=True)):
        raise RuntimeError("Could not read the TV's current package list. Nothing was changed.")
    now_all = {l[8:].strip() for l in now_all_raw.splitlines() if l.startswith("package:")}
    now_off = {l[8:].strip() for l in now_off_raw.splitlines() if l.startswith("package:")}
    enable = sorted((now_off - then_off) & then_all)
    reinstall = sorted(then_all - now_all)
    return enable, reinstall


def unlearn_since(model, bdir):
    """Runs verified after this backup are undone by restoring it: stop learning them."""
    since = os.path.getmtime(bdir)
    for run_dir in glob.glob(os.path.join(known.model_dir(model), "ai-*", "")):
        marker = os.path.join(run_dir, known.VERIFIED)
        if os.path.exists(marker) and os.path.getmtime(marker) >= since:
            known.mark_verified(run_dir, ok=False)


def restore_all(host, bdir, model=None):
    enable, reinstall = diff_to_backup(host, bdir)
    adbio.use(host)
    restored = 0
    failed = []
    for pkg in reinstall:
        out = adbio.sh(host, f"cmd package install-existing {shlex.quote(pkg)}")
        if "installed for user" in out:
            restored += 1
        else:
            out += f" -> reinstall from Play Store: market://details?id={pkg}"
            failed.append(pkg)
        tv.log(f"[{host}] reinstall {pkg}: {out}")
    for pkg in enable:
        out = adbio.sh(host, f"pm enable {shlex.quote(pkg)}")
        if "new state: enabled" in out.lower() or "new state: default" in out.lower():
            restored += 1
        else:
            failed.append(pkg)
        tv.log(f"[{host}] enable {pkg}: {out}")
    if model and not failed:
        unlearn_since(model, bdir)
    print(f"{restored} restored, {len(failed)} failed" + (f" ({', '.join(failed)})" if failed else ""))
    print("waiting 30 s so the TV saves the package state before any reboot")
    time.sleep(30)
    return restored, failed


def phase_lists(model):
    """Restorable list files for this model: its repo phases and every TVFreedom run (newest first)."""
    d = known.model_dir(model)
    runs = sorted(glob.glob(os.path.join(d, "ai-*", "")), reverse=True)
    files = known.phase_files(d)
    for r in runs:
        files += [os.path.join(r, f) for f in ("applied.txt",) if os.path.exists(os.path.join(r, f))]
        files += known.phase_files(r)
    return files


def restore_list(host, path):
    adbio.use(host)
    restored, failed = tv.restore(path)
    run_dir = os.path.dirname(os.path.abspath(path))
    if not failed and os.path.basename(run_dir).startswith("ai-"):
        known.mark_verified(run_dir, ok=False)  # undone: stop learning this run
    print(f"{restored} restored, {len(failed)} failed" + (f" ({', '.join(failed)})" if failed else ""))
    print("waiting 30 s so the TV saves the package state before any reboot")
    time.sleep(30)
    return restored, failed
