import json
import os
import threading
import time
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

def send_callback(url, ref, status, delay):
    time.sleep(delay)
    payload = json.dumps({"reference": ref, "status": status}).encode()
    req = urllib.request.Request(
        url, data=payload, headers={"Content-Type": "application/json"}, method="POST"
    )
    try:
        with urllib.request.urlopen(req, timeout=10):
            pass
    except Exception as exc:
        print(f"Callback failed for {ref}: {exc}", flush=True)

class Handler(BaseHTTPRequestHandler):
    def _send(self, code, body):
        data = json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path == "/health":
            return self._send(200, {"status": "UP"})
        return self._send(404, {"error": "not_found"})

    def do_POST(self):
        length = int(self.headers.get("Content-Length", "0"))
        body = json.loads(self.rfile.read(length) or b"{}")
        ref = body.get("reference", "UNKNOWN")
        cb_url = body.get("callbackUrl")
        delay = float(self.headers.get("X-Mock-Delay", os.getenv("MOCK_DELAY_SECONDS", "2")))
        final_status = "failed" if self.headers.get("X-Mock-Fail") == "true" else "success"

        if cb_url:
            threading.Thread(
                target=send_callback, args=(cb_url, ref, final_status, delay), daemon=True
            ).start()
        return self._send(202, {"status": "accepted", "reference": ref})

ThreadingHTTPServer(("0.0.0.0", 8083), Handler).serve_forever()
