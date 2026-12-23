"""Reboot (only after the 30 s save wait, which tv.apply already did) and check the TV reaches its home screen."""
import os
import time

import tv

from . import adbio, discover


def wait_boot(host, serial, timeout=240, boot_before="", uptime_before=None):
    """Wait for adb + sys.boot_completed and confirm a new boot. Returns (host, rebooted)."""
    deadline = time.time() + timeout
    time.sleep(20)
    seen_same_boot = False
    while time.time() < deadline:
        if adbio.connect(host, wait_s=15) and adbio.getprop(host, "sys.boot_completed") == "1":
            boot_after = adbio.boot_id(host)
            if boot_before and boot_after:
                restarted = boot_after != boot_before
            elif uptime_before is not None:
                up = adbio.uptime_seconds(host)
                restarted = True if up is None else up < uptime_before
            else:
                restarted = True
            if not restarted:
                if seen_same_boot:
                    return host, False
                seen_same_boot = True
                time.sleep(10)
                continue
            return host, True
        if ":5555" not in host:  # wireless debugging: the port may have changed
            moved = discover.relocate(serial)
            if moved:
                host = moved
                continue
        time.sleep(10)
    return "", False


def home_ok(host, shot_dir=None):
    """Press Home and check the focused window belongs to the HOME package."""
    adbio.sh(host, "input keyevent KEYCODE_WAKEUP")
    time.sleep(2)
    adbio.sh(host, "input keyevent KEYCODE_HOME")
    time.sleep(6)
    home = adbio.home_activity(host).split("/")[0]
    focus = adbio.focused_package(host)
    if shot_dir:
        adbio.use(host)
        tv.shot(os.path.join(shot_dir, "after-reboot.png"))
    print(f"home package {home or '?'}, focused {focus or '?'}")
    return bool(home) and focus == home


def reboot_and_check(host, serial, shot_dir=None):
    boot_before = adbio.boot_id(host)
    uptime_before = None if boot_before else adbio.uptime_seconds(host)
    print("rebooting the TV")
    adbio.adb("reboot", host=host, timeout=20)
    host, rebooted = wait_boot(host, serial, boot_before=boot_before, uptime_before=uptime_before)
    if not host:
        print("TV did not come back over adb within 4 min. Check it on screen.")
        return False, ""
    if not rebooted:
        print("TV did not restart.")
        return False, host
    ok = home_ok(host, shot_dir)
    print("home screen OK" if ok else "home screen NOT reached")
    return ok, host
