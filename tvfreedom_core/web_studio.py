"""Optional local 127.0.0.1:8765 CSRF-guarded Web Studio for PC users.
Strictly binds to localhost (127.0.0.1) with a per-session SecureRandom CSRF token,
letting desktop users push A2UI JSON / config.json and capture live TV screenshots."""

import html
import http.server
import json
import secrets
import subprocess
from urllib.parse import urlparse

from tvfreedom_core import config_push

CSRF_TOKEN = secrets.token_urlsafe(24)

_STUDIO_HTML = """<!doctype html>
<html lang="en" data-theme="dark">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>TVFreedom Studio — __SERIAL__</title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Google+Sans+Code:wght@400;500&family=Google+Sans+Flex:opsz,wdth,wght,GRAD,ROND@8..144,75..125,300..700,-25..0,0..100&display=swap" rel="stylesheet">
<style>
:root, [data-theme="dark"] {
  --bg: #13101F; --surface-lowest: #0D0B16; --surface-low: #1B172B;
  --surface: #201C33; --surface-high: #26213B; --surface-highest: #2C2642;
  --ink: #ECE6FA; --ink-muted: #C5BDD9; --outline: #47405C;
  --primary: #C6BFFF; --on-primary: #282173;
  --primary-container: #3E3888; --on-primary-container: #E3DFFF;
  --safe-bg: #163829; --safe-ink: #A8F2CC;
  --caution-bg: #3D2E12; --caution-ink: #FDE09D;
  --error-bg: #421A26; --error-ink: #FFC2CE;
  --body-grad: -25;
}
[data-theme="light"] {
  --bg: #FAF9FC; --surface-lowest: #FFFFFF; --surface-low: #F3F1F8;
  --surface: #EDEAF4; --surface-high: #E7E3EE; --surface-highest: #E1DCE9;
  --ink: #1D1A2B; --ink-muted: #49455A; --outline: #CAC4DA;
  --primary: #524CA4; --on-primary: #FCFAFF;
  --primary-container: #DFDCFF; --on-primary-container: #1A1264;
  --safe-bg: #D8F5E6; --safe-ink: #0B3B24;
  --caution-bg: #FEF0CA; --caution-ink: #422C00;
  --error-bg: #FFDDE3; --error-ink: #4B091B;
  --body-grad: 0;
}
* { box-sizing: border-box; }
body {
  margin: 0; background: var(--bg); color: var(--ink); line-height: 1.5;
  font-family: "Google Sans Flex", system-ui, -apple-system, sans-serif;
  font-variation-settings: "opsz" 16, "ROND" 20, "GRAD" var(--body-grad);
  transition: background-color 220ms ease, color 220ms ease;
}
.shell { max-width: 1280px; margin: 0 auto; padding: 20px 24px 36px; }
header { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 20px; }
.brand { display: flex; align-items: center; gap: 14px; }
.mark {
  width: 44px; height: 44px; border-radius: 16px; display: grid; place-items: center;
  background: var(--primary-container); color: var(--on-primary-container);
  font-weight: 700; font-variation-settings: "opsz" 48, "ROND" 80, "wdth" 110;
}
h1 {
  margin: 0; font-size: 1.55rem; font-weight: 650; letter-spacing: -0.025em;
  font-variation-settings: "opsz" 72, "ROND" 55, "wdth" 104, "GRAD" var(--body-grad);
}
.sub { margin: 2px 0 0; font-size: 0.85rem; color: var(--ink-muted); }
code, .mono { font-family: "Google Sans Code", ui-monospace, SFMono-Regular, Consolas, monospace; }
.tnum { font-variant-numeric: tabular-nums; font-feature-settings: "tnum" 1; }
.header-controls { display: flex; align-items: center; gap: 10px; }
.pill-badge {
  display: inline-flex; align-items: center; gap: 6px; padding: 6px 12px;
  border-radius: 999px; font-size: 0.78rem; font-weight: 550;
  background: var(--safe-bg); color: var(--safe-ink);
}
.pill-badge.caution { background: var(--caution-bg); color: var(--caution-ink); }
.pill-badge.error { background: var(--error-bg); color: var(--error-ink); }
.stats-strip { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; margin-bottom: 18px; }
.stat-tile { background: var(--surface-low); border-radius: 20px; padding: 14px 16px; }
.stat-label { font-size: 0.75rem; color: var(--ink-muted); margin-bottom: 4px; }
.stat-value {
  font-size: 1.25rem; font-weight: 650; letter-spacing: -0.02em;
  font-variation-settings: "opsz" 48, "ROND" 55, "GRAD" var(--body-grad);
}
.workspace { display: grid; grid-template-columns: minmax(360px, 44%) minmax(400px, 56%); gap: 18px; align-items: start; }
@media (max-width: 860px) {
  .workspace { grid-template-columns: 1fr; }
  .stats-strip { grid-template-columns: 1fr 1fr; }
}
.pane { background: var(--surface-low); border-radius: 28px; padding: 20px; }
.pane-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 12px; }
.pane-title { margin: 0; font-size: 1.05rem; font-weight: 600; font-variation-settings: "opsz" 28, "ROND" 55, "GRAD" var(--body-grad); }
.presets { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
button {
  font-family: inherit; font-size: 0.9rem; font-weight: 600; border: none; cursor: pointer;
  display: inline-flex; align-items: center; justify-content: center; gap: 8px;
  transition: border-radius 220ms cubic-bezier(0.2, 0, 0, 1), background-color 180ms ease, transform 160ms cubic-bezier(0.2, 0, 0, 1);
}
button:focus-visible, textarea:focus-visible { outline: 2px solid var(--primary); outline-offset: 2px; }
.btn-primary { background: var(--primary); color: var(--on-primary); padding: 13px 24px; border-radius: 999px; flex: 1 1 auto; }
.btn-primary:hover { border-radius: 18px; }
.btn-primary:active { border-radius: 12px; transform: scale(0.98); }
.btn-tonal { background: var(--surface-high); color: var(--ink); padding: 11px 16px; border-radius: 999px; }
.btn-tonal:hover { background: var(--surface-highest); border-radius: 16px; }
.btn-tonal:active { border-radius: 11px; transform: scale(0.97); }
.btn-chip { background: var(--surface); color: var(--ink-muted); padding: 6px 13px; font-size: 0.8rem; border-radius: 999px; }
.btn-chip:hover { background: var(--surface-highest); color: var(--ink); border-radius: 12px; }
.btn-chip:active { border-radius: 8px; transform: scale(0.97); }
textarea {
  width: 100%; min-height: 310px; resize: vertical; border: 1px solid var(--outline);
  border-radius: 20px; padding: 14px 16px; background: var(--surface-lowest); color: var(--ink);
  font-family: "Google Sans Code", ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 0.84rem; line-height: 1.55;
}
.actions { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 14px; }
.status-line {
  margin-top: 12px; padding: 10px 14px; border-radius: 14px; background: var(--surface);
  color: var(--ink-muted); font-size: 0.83rem; min-height: 40px;
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
}
.tv-stage {
  position: relative; aspect-ratio: 16 / 9; width: 100%; border-radius: 20px;
  background: var(--surface-lowest); overflow: hidden; display: grid; place-items: center;
}
.tv-stage img { width: 100%; height: 100%; object-fit: contain; display: none; }
.tv-empty { text-align: center; padding: 24px; max-width: 320px; color: var(--ink-muted); }
.tv-empty svg { width: 52px; height: 52px; color: var(--primary); margin-bottom: 8px; }
.tv-empty h3 { margin: 0 0 4px; color: var(--ink); font-size: 1rem; font-variation-settings: "opsz" 28, "ROND" 55; }
.tv-empty p { margin: 0; font-size: 0.82rem; }
/* Light/dark switch: old theme stays still, new theme is revealed by a soft-edged circle growing from the
   toggle (toggleTheme writes the keyframes and animates --vt-r). */
@property --vt-r { syntax: "<length>"; inherits: false; initial-value: 0px; }
::view-transition-group(root), ::view-transition-image-pair(root), ::view-transition-old(root) { animation: none; }
::view-transition-old(root), ::view-transition-new(root) {
  mix-blend-mode: normal; height: 100%; width: 100%;
  object-fit: none; object-position: top left; overflow: clip;
}
::view-transition-old(root) { z-index: 1; }
::view-transition-new(root) { z-index: 2; }
.theme-switching *, .theme-switching *::before, .theme-switching *::after { transition: none !important; }
</style>
</head>
<body>
<div class="shell">
  <header>
    <div class="brand">
      <div class="mark" aria-hidden="true">TV</div>
      <div>
        <h1>TVFreedom Local Studio</h1>
        <p class="sub">Bound to <code class="tnum">127.0.0.1</code> · Target <code class="tnum">__SERIAL__</code></p>
      </div>
    </div>
    <div class="header-controls">
      <span id="jsonBadge" class="pill-badge tnum">Valid JSON</span>
      <button type="button" class="btn-tonal" id="themeBtn" onclick="toggleTheme(event)">Light theme</button>
    </div>
  </header>

  <section class="stats-strip" aria-label="Studio telemetry">
    <div class="stat-tile"><div class="stat-label">Payload size</div><div id="statBytes" class="stat-value tnum">0 B</div></div>
    <div class="stat-tile"><div class="stat-label">Top-level keys</div><div id="statKeys" class="stat-value tnum">0</div></div>
    <div class="stat-tile"><div class="stat-label">Last ADB round-trip</div><div id="statRtt" class="stat-value tnum">—</div></div>
  </section>

  <main class="workspace">
    <section class="pane" aria-labelledby="editorTitle">
      <div class="pane-head">
        <h2 id="editorTitle" class="pane-title">A2UI Home Layout JSON</h2>
        <span class="sub tnum">Ctrl+Enter to push</span>
      </div>
      <div class="presets">
        <button type="button" class="btn-chip" onclick="loadSample('cinema')">Cinema dusk</button>
        <button type="button" class="btn-chip" onclick="loadSample('minimal')">Minimal clock</button>
        <button type="button" class="btn-chip" onclick="loadSample('editorial')">Editorial rail</button>
        <button type="button" class="btn-chip" onclick="formatJson()">Format JSON</button>
      </div>
      <textarea id="a2ui" spellcheck="false" placeholder='{"version": 1, "theme": {"mode": "dusk"}, "sections": []}'></textarea>
      <div class="actions">
        <button type="button" class="btn-primary" onclick="push()">Push Layout to TV</button>
        <button type="button" class="btn-tonal" onclick="shot()">Capture TV</button>
      </div>
      <div id="st" class="status-line tnum">
        <span id="stText">Ready when you are — paste or pick a layout above.</span>
        <span id="stTime"></span>
      </div>
    </section>

    <section class="pane" aria-labelledby="stageTitle">
      <div class="pane-head">
        <h2 id="stageTitle" class="pane-title">Live TV Frame</h2>
        <span id="frameMeta" class="sub tnum">No frame captured yet</span>
      </div>
      <div class="tv-stage">
        <div id="emptyState" class="tv-empty">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <rect x="2" y="4" width="20" height="13" rx="3"></rect><path d="M8 21h8M12 17v4"></path>
          </svg>
          <h3>Inspect your TV screen</h3>
          <p>Push an A2UI layout or click Capture TV to pull a lossless PNG over ADB.</p>
        </div>
        <img id="img" alt="Live TV screenshot">
      </div>
    </section>
  </main>
</div>
<script>
const T = "__CSRF__";
const SAMPLES = {
  cinema: {
    version: 1, theme: { surface: "#13101F", accent: "#C6BFFF" },
    hero: { style: "cinematic", greeting: "Evening cinema", showClock: true },
    favourites: ["org.jellyfin.androidtv", "com.netflix.ninja", "com.google.android.youtube.tv"], columns: 4
  },
  minimal: {
    version: 1, theme: { surface: "#0D0B16", accent: "#8AD8BA" },
    hero: { style: "stage", greeting: "Quiet evening", showClock: true },
    favourites: ["org.smarttube.stable", "com.plexapp.android"], columns: 3
  },
  editorial: {
    version: 1, theme: { surface: "#1B172B", accent: "#F6BE4F" },
    hero: { style: "corner", greeting: "Tonight's lineup", showClock: true },
    favourites: ["com.spotify.tv.android", "org.jellyfin.androidtv", "com.disney.disneyplus", "com.amazon.amazonvideo.livingroom"], columns: 4
  }
};
const editor = document.getElementById("a2ui");
const badge = document.getElementById("jsonBadge");
const statBytes = document.getElementById("statBytes");
const statKeys = document.getElementById("statKeys");
const statRtt = document.getElementById("statRtt");
const stText = document.getElementById("stText");
const stTime = document.getElementById("stTime");
const img = document.getElementById("img");
const emptyState = document.getElementById("emptyState");
const frameMeta = document.getElementById("frameMeta");

function fmtBytes(n) { return n < 1024 ? n + " B" : (n / 1024).toFixed(1) + " KB"; }
function inspectJson() {
  const raw = editor.value.trim();
  statBytes.textContent = fmtBytes(new TextEncoder().encode(raw).length);
  if (!raw) { badge.className = "pill-badge caution tnum"; badge.textContent = "Empty draft"; statKeys.textContent = "0"; return; }
  try {
    const parsed = JSON.parse(raw);
    statKeys.textContent = String(parsed && typeof parsed === "object" && !Array.isArray(parsed) ? Object.keys(parsed).length : 1);
    badge.className = "pill-badge tnum"; badge.textContent = "Valid JSON";
  } catch (e) {
    badge.className = "pill-badge error tnum"; badge.textContent = "Syntax error"; statKeys.textContent = "—";
  }
}
function loadSample(name) { editor.value = JSON.stringify(SAMPLES[name], null, 2); inspectJson(); }
function formatJson() {
  try { editor.value = JSON.stringify(JSON.parse(editor.value), null, 2); inspectJson(); }
  catch (e) { stText.textContent = "Cannot format: " + e.message; }
}
async function push() {
  const t0 = performance.now();
  stText.textContent = "Pushing A2UI layout over ADB…";
  const r = await fetch("/api/a2ui", { method: "POST", headers: { "X-CSRF-Token": T }, body: editor.value });
  statRtt.textContent = Math.round(performance.now() - t0) + " ms";
  stText.textContent = await r.text();
  stTime.textContent = new Date().toLocaleTimeString();
  if (r.ok) shot();
}
function shot() {
  const t0 = performance.now();
  frameMeta.textContent = "Capturing screencap…";
  img.onload = () => {
    emptyState.style.display = "none"; img.style.display = "block";
    statRtt.textContent = Math.round(performance.now() - t0) + " ms";
    frameMeta.textContent = img.naturalWidth + "×" + img.naturalHeight + " · " + new Date().toLocaleTimeString();
  };
  img.onerror = () => { frameMeta.textContent = "Screenshot unavailable"; };
  img.src = "/api/screenshot?t=" + Date.now();
}
const reducedMotion = matchMedia("(prefers-reduced-motion: reduce)");
const REVEAL_MS = 1000;
const REVEAL_FEATHER = 36;   // px width of the blurred seam between the two themes
const GROW_TO = 0.10, EASE_BACK = 0.02, GROW_END = 0.30, BACK_END = 0.55;
function revealEase(n = 96) {
  const out = (u) => Math.sin((u * Math.PI) / 2);
  const io = (u) => (1 - Math.cos(u * Math.PI)) / 2;
  const pts = [];
  for (let i = 0; i <= n; i++) {
    const p = i / n;
    const v = p < GROW_END ? GROW_TO * out(p / GROW_END)
      : p < BACK_END ? GROW_TO - EASE_BACK * io((p - GROW_END) / (BACK_END - GROW_END))
      : (GROW_TO - EASE_BACK) + (1 - GROW_TO + EASE_BACK) * io((p - BACK_END) / (1 - BACK_END));
    pts.push((i === n ? 1 : v).toFixed(4));
  }
  return "linear(" + pts.join(",") + ")";
}
function applyTheme(next) {
  document.documentElement.setAttribute("data-theme", next);
  document.getElementById("themeBtn").textContent = next === "dark" ? "Light theme" : "Dark theme";
}
let activeVt = null;
let fallbackTimer = 0;
function endSwitch() {
  activeVt = null;
  clearTimeout(fallbackTimer);
  document.documentElement.classList.remove("theme-switching");
  const st = document.getElementById("vt-origin");
  if (st) st.remove();
}
function toggleTheme(ev) {
  const root = document.documentElement;
  const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
  clearTimeout(fallbackTimer);
  if (activeVt) {
    try { activeVt.skipTransition(); } catch (e) {}
    activeVt = null;
  }
  if (!document.startViewTransition || reducedMotion.matches) {
    root.classList.remove("theme-switching");
    const stale = document.getElementById("vt-origin");
    if (stale) stale.remove();
    applyTheme(next);
    return;
  }
  const btn = document.getElementById("themeBtn");
  const r = btn.getBoundingClientRect();
  const x = r.left + r.width / 2, y = r.top + r.height / 2;
  const viewH = Math.max(innerHeight, root.clientHeight);
  const viewW = Math.max(innerWidth, root.clientWidth);
  const radius = Math.ceil(Math.hypot(Math.max(x, viewW - x), Math.max(y, viewH - y)));
  const cx = Math.round(x), cy = Math.round(y);
  let st = document.getElementById("vt-origin");
  if (!st) {
    st = document.createElement("style");
    st.id = "vt-origin";
    document.head.appendChild(st);
  }
  // A radial mask (not clip-path) so the light/dark seam is a soft, blurred band.
  const end = radius + REVEAL_FEATHER;
  const grad = "radial-gradient(circle at " + cx + "px " + cy + "px,#000 calc(var(--vt-r) - " + REVEAL_FEATHER + "px),transparent var(--vt-r))";
  st.textContent = "@keyframes theme-reveal{from{--vt-r:0px}to{--vt-r:" + end + "px}}::view-transition-new(root){--vt-r:0px;-webkit-mask-image:" + grad + ";mask-image:" + grad + ";animation:theme-reveal " + REVEAL_MS + "ms " + revealEase() + " both}";
  root.classList.add("theme-switching");
  // A transition that never starts (hidden tab) must not leave the toggle dead.
  let applied = false;
  const applyOnce = () => {
    if (applied) return;
    applied = true;
    clearTimeout(fallbackTimer);
    applyTheme(next);
  };
  const vt = document.startViewTransition(applyOnce);
  activeVt = vt;
  fallbackTimer = setTimeout(() => {
    if (!applied && activeVt === vt) { applyOnce(); endSwitch(); }
  }, REVEAL_MS + 400);
  vt.finished.catch(() => {}).then(() => {
    if (activeVt === vt) endSwitch();   // a newer switch owns the class and style now
  });
}
editor.addEventListener("input", inspectJson);
document.addEventListener("keydown", (e) => { if ((e.ctrlKey || e.metaKey) && e.key === "Enter") { e.preventDefault(); push(); } });
loadSample("cinema");
</script>
</body>
</html>"""


def run_studio(serial: str, port: int = 8765, adb_bin: str = "adb") -> None:
    """Start the localhost-only TVFreedom PC Web Studio."""
    safe_serial = html.escape(serial, quote=True)

    class Handler(http.server.BaseHTTPRequestHandler):
        def _send(self, code: int, ctype: str, body: bytes) -> None:
            self.send_response(code)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(body)

        def do_GET(self) -> None:
            path = urlparse(self.path).path
            if path == "/":
                page = _STUDIO_HTML.replace("__SERIAL__", safe_serial).replace("__CSRF__", CSRF_TOKEN)
                self._send(200, "text/html; charset=utf-8", page.encode("utf-8"))
            elif path == "/api/screenshot":
                proc = subprocess.run(
                    [adb_bin, "-s", serial, "exec-out", "screencap", "-p"],
                    stdout=subprocess.PIPE,
                    timeout=30,
                )
                if proc.returncode == 0 and proc.stdout.startswith(b"\x89PNG"):
                    self._send(200, "image/png", proc.stdout)
                else:
                    self._send(500, "text/plain", b"Screenshot unavailable")
            else:
                self._send(404, "text/plain", b"Not found")

        def do_POST(self) -> None:
            if self.headers.get("X-CSRF-Token") != CSRF_TOKEN:
                self._send(403, "text/plain", b"Invalid CSRF token")
                return
            length = min(int(self.headers.get("Content-Length", "0")), 2 * 1024 * 1024)
            body = self.rfile.read(length)
            path = urlparse(self.path).path
            if path == "/api/a2ui":
                try:
                    json.loads(body.decode("utf-8"))
                    res = config_push.push_bytes(serial, "a2ui", body, adb_bin=adb_bin)
                    self._send(200, "text/plain", f"Pushed A2UI: {res}".encode("utf-8"))
                except Exception as exc:
                    self._send(400, "text/plain", f"Error: {exc}".encode("utf-8"))
            else:
                self._send(404, "text/plain", b"Not found")

    srv = http.server.ThreadingHTTPServer(("127.0.0.1", port), Handler)
    print(f"TVFreedom PC Studio listening on http://127.0.0.1:{port} (target {serial})")
    try:
        srv.serve_forever()
    finally:
        srv.server_close()
