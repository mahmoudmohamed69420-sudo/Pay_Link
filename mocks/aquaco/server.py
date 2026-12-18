import os
import re
import time
import uuid
from decimal import Decimal
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

BILL_DUE = Decimal("250.00")

class Handler(BaseHTTPRequestHandler):
    def _send_xml(self, code, xml_body):
        data = xml_body.encode()
        self.send_response(code)
        self.send_header("Content-Type", "text/xml; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path == "/health":
            return self._send_xml(200, "<status>UP</status>")
        return self._send_xml(404, "<error>not_found</error>")

    def do_POST(self):
        delay = float(self.headers.get("X-Mock-Delay", os.getenv("MOCK_DELAY_SECONDS", "2")))
        if delay > 0:
            time.sleep(delay)
        length = int(self.headers.get("Content-Length", "0"))
        body = self.rfile.read(length).decode("utf-8", errors="ignore")
        match = re.search(r"<(?:\w+:)?amount>\s*([0-9]+(?:\.[0-9]+)?)\s*</(?:\w+:)?amount>", body, re.IGNORECASE)
        amount = Decimal(match.group(1)) if match else Decimal("0.00")

        if self.headers.get("X-Mock-Fail") == "true" or amount > BILL_DUE:
            fault = (
                "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
                "<soap:Body><soap:Fault><faultcode>OVERPAYMENT</faultcode>"
                "<faultstring>Payment exceeds bill amount or was rejected</faultstring>"
                "</soap:Fault></soap:Body></soap:Envelope>"
            )
            return self._send_xml(422, fault)

        ref = f"AQA-{uuid.uuid4().hex[:8].upper()}"
        resp = (
            "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            f"<soap:Body><PayWaterResponse><status>PAID</status><billerRef>{ref}</billerRef>"
            f"<amountDue>{BILL_DUE}</amountDue></PayWaterResponse></soap:Body></soap:Envelope>"
        )
        return self._send_xml(200, resp)

ThreadingHTTPServer(("0.0.0.0", 8082), Handler).serve_forever()
