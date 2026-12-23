"""Optional local 127.0.0.1 CSRF-guarded Web Studio for PC users.

Strictly binds to localhost (127.0.0.1) with Host/Origin checks and a per-session
CSRF token, letting desktop users validate and push A2UI v1.0 layouts and capture
TV screenshots over ADB.
"""

from __future__ import annotations

import html
import http.server
import os
import secrets
import socket
import sys
import threading
from typing import Sequence
from urllib.parse import parse_qs, urlparse

from tvfreedom_core import a2ui_check, config_push

_STUDIO_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "studio")
_STATIC_ROUTES: dict[str, tuple[str, str]] = {
    "/studio.css": ("studio.css", "text/css; charset=utf-8"),
    "/studio.js": ("studio.js", "application/javascript; charset=utf-8"),
    "/samples.js": ("samples.js", "application/javascript; charset=utf-8"),
}
_CSP = "default-src 'self'; img-src 'self' blob:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'"


class _ExclusiveThreadingHTTPServer(http.server.ThreadingHTTPServer):
    allow_reuse_address = os.name != "nt"

    def server_bind(self) -> None:
        if os.name == "nt" and hasattr(socket, "SO_EXCLUSIVEADDRUSE"):
            self.socket.setsockopt(socket.SOL_SOCKET, socket.SO_EXCLUSIVEADDRUSE, 1)
        super().server_bind()


def _read_static(filename: str) -> bytes:
    with open(os.path.join(_STUDIO_DIR, filename), "rb") as fh:
        return fh.read()


def create_studio_server(
    serial: str,
    port: int = 8765,
    adb_bin: str | Sequence[str] = "adb",
    *,
    token: str | None = None,
    backup_dir: str | None = None,
    show_wait_s: float = 1.5,
) -> tuple[_ExclusiveThreadingHTTPServer, str]:
    """Build and bind the localhost Web Studio server. Returns (server, csrf_token)."""
    csrf_token = token or secrets.token_urlsafe(24)
    token_bytes = csrf_token.encode("utf-8")
    safe_serial = html.escape(serial, quote=True)
    index_template = _read_static("index.html").decode("utf-8")
    adb_lock = threading.Lock()

    class Handler(http.server.BaseHTTPRequestHandler):
        def setup(self) -> None:
            super().setup()
            self.connection.settimeout(15)

        def log_message(self, format: str, *args: object) -> None:
            return

        def _send(self, code: int, ctype: str, body: bytes) -> None:
            self.send_response(code)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-store")
            self.send_header("X-Frame-Options", "DENY")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Referrer-Policy", "no-referrer")
            self.send_header("Content-Security-Policy", _CSP)
            self.end_headers()
            self.wfile.write(body)

        def _send_text(self, code: int, text: str) -> None:
            self._send(code, "text/plain; charset=utf-8", text.encode("utf-8"))

        def _guard(self, *, is_post: bool = False, require_token: bool = False) -> bool:
            bound_port = self.server.server_port
            allowed_hosts = {f"127.0.0.1:{bound_port}", f"localhost:{bound_port}"}
            host = (self.headers.get("Host") or "").strip().lower()
            if host not in allowed_hosts:
                self._send_text(403, "Forbidden host")
                return False
            if is_post:
                origin = (self.headers.get("Origin") or "").strip().lower()
                if origin and origin not in {f"http://127.0.0.1:{bound_port}", f"http://localhost:{bound_port}"}:
                    self._send_text(403, "Forbidden origin")
                    return False
            if require_token:
                got = (self.headers.get("X-CSRF-Token") or "").encode("utf-8")
                if not secrets.compare_digest(got, token_bytes):
                    self._send_text(403, "Invalid CSRF token")
                    return False
            return True

        def do_GET(self) -> None:
            if not self._guard():
                return
            path = urlparse(self.path).path
            if path == "/":
                page = index_template.replace("__SERIAL__", safe_serial).replace("__CSRF__", csrf_token)
                self._send(200, "text/html; charset=utf-8", page.encode("utf-8"))
                return
            if path == "/favicon.ico":
                self._send(204, "image/x-icon", b"")
                return
            if path in _STATIC_ROUTES:
                filename, ctype = _STATIC_ROUTES[path]
                self._send(200, ctype, _read_static(filename))
                return
            if path == "/api/screenshot":
                if not self._guard(require_token=True):
                    return
                if not adb_lock.acquire(blocking=False):
                    self._send_text(409, "Busy: another TV operation is in progress")
                    return
                try:
                    png = config_push.capture_screenshot(serial, adb_bin=adb_bin)
                    self._send(200, "image/png", png)
                except config_push.PushError as exc:
                    code = 504 if "timed out" in str(exc).lower() else 500
                    self._send_text(code, str(exc))
                finally:
                    adb_lock.release()
                return
            self._send_text(404, "Not found")

        def do_POST(self) -> None:
            if not self._guard(is_post=True, require_token=True):
                return
            parsed_url = urlparse(self.path)
            if parsed_url.path != "/api/a2ui":
                self._send_text(404, "Not found")
                return

            raw_len = self.headers.get("Content-Length")
            if raw_len is None:
                self._send_text(411, "Content-Length header is required")
                return
            try:
                length = int(raw_len.strip())
            except ValueError:
                self._send_text(400, "Invalid Content-Length")
                return
            if length < 0:
                self._send_text(400, "Invalid Content-Length")
                return
            if length > a2ui_check.MAX_BYTES:
                self._send_text(413, f"Payload too large (max {a2ui_check.MAX_BYTES} bytes)")
                return

            try:
                body = self.rfile.read(length)
            except TimeoutError:
                self._send_text(408, "Request body timed out")
                return

            try:
                clean_bytes = a2ui_check.validate_a2ui(body)
            except a2ui_check.A2uiError as exc:
                self._send_text(422, f"Invalid A2UI layout: {exc}")
                return

            if not adb_lock.acquire(blocking=False):
                self._send_text(409, "Busy: another TV operation is in progress")
                return
            try:
                res = config_push.push_a2ui_safe(serial, clean_bytes, adb_bin=adb_bin, backup_dir=backup_dir)
                qs = parse_qs(parsed_url.query)
                want_show = (qs.get("show", ["1"])[0] or "1") != "0"
                if want_show:
                    try:
                        config_push.show_on_tv(serial, adb_bin=adb_bin, wait_s=show_wait_s)
                    except config_push.PushError as exc:
                        code = 504 if "timed out" in str(exc).lower() else 500
                        self._send_text(code, f"Saved, but could not restart Home: {exc}")
                        return
                    self._send_text(200, f"Pushed A2UI and restarted TVFreedom Home: {res}")
                else:
                    self._send_text(200, f"Pushed A2UI (saved for next Home open): {res}")
            except config_push.PushError as exc:
                code = 504 if "timed out" in str(exc).lower() else 500
                self._send_text(code, f"Push failed: {exc}")
            finally:
                adb_lock.release()

    srv = _ExclusiveThreadingHTTPServer(("127.0.0.1", port), Handler)
    return srv, csrf_token


def run_studio(serial: str, port: int = 8765, adb_bin: str | Sequence[str] = "adb") -> None:
    """Start the localhost-only TVFreedom PC Web Studio."""
    try:
        srv, _ = create_studio_server(serial, port=port, adb_bin=adb_bin)
    except OSError:
        print(f"Port {port} is in use, try --port", file=sys.stderr)
        sys.exit(1)
    print(f"TVFreedom PC Studio listening on http://127.0.0.1:{srv.server_port} (target {serial})")
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        print("\nTVFreedom PC Studio stopped.")
    finally:
        srv.server_close()
