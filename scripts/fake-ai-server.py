#!/usr/bin/env python3
"""A fake OpenAI-compatible server for testing the AI assistant on the device without a real key.

    python3 scripts/fake-ai-server.py &     # listens on 127.0.0.1:8077
    adb reverse tcp:8077 tcp:8077           # the device's 127.0.0.1:8077 reaches it

Base URL http://127.0.0.1:8077/v1. Key "good-key-123": answers "привет" and lists 21 models;
"limit-key-123": HTTP 429 with Retry-After 42; any other key: HTTP 401. Requests are logged
to stderr. See docs/DEVICE_TESTING.md.
"""
import json, sys
from http.server import BaseHTTPRequestHandler, HTTPServer
class H(BaseHTTPRequestHandler):
    def reply(self, code, obj, headers={}):
        b=json.dumps(obj, ensure_ascii=False).encode()
        self.send_response(code); self.send_header('Content-Type','application/json')
        for k,v in headers.items(): self.send_header(k,v)
        self.send_header('Content-Length',str(len(b))); self.end_headers(); self.wfile.write(b)
    def auth(self):
        a=self.headers.get('Authorization','')
        if a=='Bearer good-key-123': return True
        if a=='Bearer limit-key-123': self.reply(429,{"error":{"message":"Rate limit reached for requests"}},{"Retry-After":"42"}); return False
        self.reply(401,{"error":{"message":"Invalid API key: "+a[7:]}}); return False
    def do_GET(self):
        sys.stderr.write("GET %s auth=%s\n"%(self.path, 'yes' if self.headers.get('Authorization') else 'no'))
        if not self.auth(): return
        if self.path=='/v1/models': self.reply(200,{"data":[{"id":"m%02d"%i} for i in range(20)]+[{"id":"fake-llama-70b"}]})
        else: self.reply(404,{"error":"no"})
    def do_POST(self):
        body=self.rfile.read(int(self.headers['Content-Length']))
        sys.stderr.write("POST %s %s\n"%(self.path, body.decode()))
        if not self.auth(): return
        self.reply(200,{"choices":[{"message":{"role":"assistant","content":"привет"}}]})
HTTPServer(('127.0.0.1',8077),H).serve_forever()
