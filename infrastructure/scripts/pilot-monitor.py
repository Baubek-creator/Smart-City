"""Run from an independent monitoring host once per minute (Python 3)."""
import json
import os
import sys
import time
from urllib.parse import urlsplit
from urllib.request import Request, urlopen

base = os.environ["PUBLIC_URL"].rstrip("/")
if urlsplit(base).scheme != "https":
    sys.exit("PUBLIC_URL must use HTTPS")
start = time.monotonic()
try:
    with urlopen(base + "/api/reference-data/categories", timeout=10) as response:
        if urlsplit(response.geturl()).scheme != "https" or not isinstance(json.load(response), list):
            raise ValueError("unexpected response")
    seconds = time.monotonic() - start
    if seconds > float(os.environ.get("MONITOR_MAX_SECONDS", "5")):
        raise TimeoutError("latency threshold exceeded")
    print(json.dumps({"service": "smart-shymkent", "ok": True, "latency_seconds": round(seconds, 3)}))
except Exception as error:
    event = {"service": "smart-shymkent", "ok": False, "reason": type(error).__name__}
    print(json.dumps(event), file=sys.stderr)
    hook = os.environ.get("ALERT_WEBHOOK_URL")
    if hook:
        if urlsplit(hook).scheme != "https":
            sys.exit("ALERT_WEBHOOK_URL must use HTTPS")
        request = Request(hook, data=json.dumps(event).encode(), headers={"Content-Type": "application/json"})
        with urlopen(request, timeout=10):
            pass
    sys.exit(1)
