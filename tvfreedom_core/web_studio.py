"""Optional local 127.0.0.1:8765 CSRF-guarded Web Studio for PC users.
Strictly binds to localhost (127.0.0.1) with a per-session SecureRandom CSRF token,
letting desktop users push A2UI JSON / config.json and capture live TV screenshots."""

import http.server
import json
import secrets
import subprocess
from urllib.parse import urlparse

from tvfreedom_core import config_push

CSRF_TOKEN = secrets.token_urlsafe(24)


def run_studio(serial: str, port: int = 8765, adb_bin: str = "adb") -> None:
    """Start the localhost-only TVFreedom PC Web Studio."""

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
                html = f"""<!doctype html><html><head><title>TVFreedom PC Studio</title></head>
<body style="font-family:system-ui;background:#0e1118;color:#fff;max-width:720px;margin:24px auto">
<h2>TVFreedom Local Studio ({serial})</h2>
<textarea id="a2ui" rows="12" style="width:100%;background:#181d29;color:#fff" placeholder="Paste A2UI JSON..."></textarea><br>
<button onclick="push()">Push A2UI JSON to TV</button> <button onclick="shot()">Refresh Screenshot</button>
<p id="st"></p><img id="img" style="max-width:100%;border-radius:12px">
<script>const T="{CSRF_TOKEN}";
async function push(){{const r=await fetch('/api/a2ui',{{method:'POST',headers:{{'X-CSRF-Token':T}},body:a2ui.value}});st.textContent=await r.text();}}
function shot(){{img.src='/api/screenshot?t='+Date.now();}}</script></body></html>"""
                self._send(200, "text/html; charset=utf-8", html.encode("utf-8"))
            elif path == "/api/screenshot":
                proc = subprocess.run([adb_bin, "-s", serial, "exec-out", "screencap", "-p"], stdout=subprocess.PIPE, timeout=30)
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
