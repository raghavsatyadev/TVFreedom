<div align="center">

# 📺 TVFreedom

**Clean up ads, tracking, and unwanted apps on your Android TV or Fire TV right from your phone over Wi-Fi.**

No computer, no root, no technical setup. Review every change before it runs, and undo everything in one tap.

[![Latest Release](https://img.shields.io/github/v/release/raghavsatyadev/TVFreedom?style=flat-square&label=Release&color=2563eb)](https://github.com/raghavsatyadev/TVFreedom/releases/latest)
[![Works With](https://img.shields.io/badge/TVs-Android%20TV%20%7C%20Google%20TV%20%7C%20Fire%20TV-0f766e?style=flat-square)](#good-to-know)
[![Safety](https://img.shields.io/badge/Restore-One--Tap%20Undo-16a34a?style=flat-square)](#what-it-improves)
[![License: MIT](https://img.shields.io/badge/License-MIT-f59e0b?style=flat-square)](LICENSE)

[Download APK](https://github.com/raghavsatyadev/TVFreedom/releases/latest/download/TVFreedom.apk) · [All Releases](https://github.com/raghavsatyadev/TVFreedom/releases/latest) · [Developer Notes](docs/tvfreedom-android.md)

</div>

| Set up | Pick your TV | Connecting | Approve on TV |
| :---: | :---: | :---: | :---: |
| ![Setup screen](docs/screenshots/setup.png) | ![Pick your TV](docs/screenshots/pick-tv.jpg) | ![Connecting to the TV](docs/screenshots/connecting.jpg) | ![Allow debugging on the TV](docs/screenshots/tv-allow-debugging.jpg) |

---

## What It Improves

<table>
  <tr>
    <td width="50%">
      <strong>⚡ Faster, Cleaner TV</strong><br>
      Turns off background bloatware and promo apps so menus open faster and free up memory — plus an optional clean home screen and screensaver.
    </td>
    <td width="50%">
      <strong>🛡️ Fewer Ads &amp; Less Tracking</strong><br>
      Disables manufacturer ad, recommendation, telemetry, and auto-install services (and optionally blocks pushy firmware updates).
    </td>
  </tr>
  <tr>
    <td>
      <strong>✅ Built-In Safety Guard</strong><br>
      Never touches critical TV parts (system, Wi-Fi, remote, HDMI inputs, Cast, or voice). You review every change and confirm with <strong>GO</strong>.
    </td>
    <td>
      <strong>↩️ One-Tap Restore</strong><br>
      Saves a backup before changing anything. Open TVFreedom anytime, pick your TV, and tap <strong>Restore</strong> to put everything back.
    </td>
  </tr>
</table>

---

## How to Use

### 1. Install on your phone
1. Download **[TVFreedom.apk](https://github.com/raghavsatyadev/TVFreedom/releases/latest/download/TVFreedom.apk)** and install it.
2. Allow local network access when asked so it can find your TV on Wi-Fi.
3. Choose how it builds recommendations (changeable anytime): **No AI** (built-in safety lists — works great for most TVs), **Gemini Nano** (free, on-device on supported phones), **Claude in Termux**, or **Claude API**.

### 2. Enable debugging on your TV *(one time only)*
1. **Enable Developer options:** Settings → System → About → click **Android TV OS build** 7 times *(older TVs: Device Preferences → About → Build; Fire TV: My Fire TV → About → device name)*.
2. **Enable network debugging:** In Developer options, turn on **Wireless debugging** (Android 11+) or **USB + Network debugging** *(Fire TV: ADB debugging)*.
3. Keep both your phone and TV on the **same Wi-Fi**.

### 3. Clean up
1. Tap **Find my TV** on your phone and pick your TV.
2. On the TV, check **Always allow** on *Allow debugging?* and press **OK**.
3. Review the plan, type **GO** to confirm, and wait for the TV to reboot. To undo later, tap **Restore**.

**Set up by an AI agent:** every phone app setting reads and writes as one JSON file over adb; see [docs/agent-settings.md](docs/agent-settings.md).

## Good to Know

- Works with most Android TV / Google TV brands (Xiaomi, TCL, Sony, Philips, Nvidia Shield) and Fire TV.
- Changes only affect the TV's user profile; both **Restore** and a factory reset bring everything back. You can turn debugging back off when done.

<details>
<summary>For developers</summary>

The Android app lives in `tvfreedom-android/` (see [docs/tvfreedom-android.md](docs/tvfreedom-android.md)) and the optional clean TV launcher lives in `launcher/`. Build the Android app with:

```bash
bash scripts/gradle-agent.sh :androidCMP:assembleRelease
```

`tvfreedom.py` provides the same cleanup flow over `adb` from a PC.

</details>

## Thanks

TV bloatware lists covering 131 models across 44 brands come from [Clean Your TV](https://github.com/Gathin23/cleanyourtv) and the [Clean Your TV app](https://github.com/udhaykumarbala/cleanyourtv-app) (MIT). See [THIRD-PARTY-NOTICES](THIRD-PARTY-NOTICES).

---

## Support

<div align="center">

<a href="https://raghavsatyadev.github.io/donate/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raghavsatyadev.github.io/donate/card-dark.png">
    <img src="https://raghavsatyadev.github.io/donate/card-light.png" width="720" alt="Support my work: scan the QR or copy the UPI ID satyadev@goaxb">
  </picture>
</a>

</div>

```text
satyadev@goaxb
```

<div align="center">

Outside India:

[![Sponsor on GitHub](https://img.shields.io/badge/Sponsor_on-GitHub-ea4aaa?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/raghavsatyadev)

</div>

## License

Licensed under the [MIT License](LICENSE).
