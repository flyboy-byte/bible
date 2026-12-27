#!/usr/bin/env python3
"""Keeps thoughts the same across devices. Stdlib only. Newest change to each thought wins.

POST /sync  with "Authorization: Bearer <join code>" and a JSON list of thoughts; answers with the merged list.
Each join code gets its own file, named by the code's hash. Listens on localhost: put nginx with TLS in front.
    BIBLE_DATA=/var/lib/biblesync BIBLE_CODES=<hash>,<hash> ./biblesync.py
A code's hash: printf %s "$code" | sha256sum
"""
import hashlib, json, os, threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DATA = os.environ.get("BIBLE_DATA", "data")
CODES = set(filter(None, os.environ.get("BIBLE_CODES", "").split(",")))
PORT = int(os.environ.get("PORT", "8791"))
MAX_BYTES = 5_000_000
lock = threading.Lock()


def merge(a, b):
    newest = {}
    for t in a + b:
        if t["id"] not in newest or t["updated"] > newest[t["id"]]["updated"]:
            newest[t["id"]] = t
    return list(newest.values())


def valid(thoughts):
    return isinstance(thoughts, list) and all(
        isinstance(t, dict) and isinstance(t.get("id"), str) and type(t.get("updated")) is int for t in thoughts)


class Handler(BaseHTTPRequestHandler):
    timeout = 30

    def do_POST(self):
        code = self.headers.get("Authorization", "").removeprefix("Bearer ")
        name = hashlib.sha256(code.encode()).hexdigest()
        if self.path != "/sync" or name not in CODES:
            return self.send_error(403)
        try:
            length = int(self.headers.get("Content-Length", ""))
            if not 0 < length <= MAX_BYTES:
                return self.send_error(413)
            sent = json.loads(self.rfile.read(length))
        except ValueError:
            return self.send_error(400)
        if not valid(sent):
            return self.send_error(400)
        path = os.path.join(DATA, name + ".json")
        with lock:
            kept = []
            if os.path.exists(path):
                with open(path) as f:
                    kept = json.load(f)
            merged = merge(kept, sent)
            os.makedirs(DATA, exist_ok=True)
            with open(path + ".tmp", "w") as f:
                json.dump(merged, f)
            os.replace(path + ".tmp", path)
        body = json.dumps(merged).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


if __name__ == "__main__":
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
