import json
import os
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

class Handler(BaseHTTPRequestHandler):
    def _send(self, code, body):
        data = json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        parsed = urlparse(self.path)
        if parsed.path == "/health":
            return self._send(200, {"status": "UP"})
        if parsed.path == "/inquiry":
            meter = parse_qs(parsed.query).get("meter", [""])[0]
            return self._send(200, {"meterNumber": meter, "amount": "350.00", "currency": "EGP"})
        return self._send(404, {"error": "not_found"})

    def do_POST(self):
        delay = float(self.headers.get("X-Mock-Delay", os.getenv("MOCK_DELAY_SECONDS", "0")))
        if delay > 0:
            time.sleep(delay)
        length = int(self.headers.get("Content-Length", "0"))
        _ = self.rfile.read(length) if length else b""
        if self.headers.get("X-Mock-Fail") == "true":
            return self._send(422, {"status": "FAILED", "error": "MOCK_REFUSED"})
        return self._send(200, {"status": "PAID", "billerRef": f"ELC-{uuid.uuid4().hex[:8].upper()}"})

ThreadingHTTPServer(("0.0.0.0", 8081), Handler).serve_forever()
