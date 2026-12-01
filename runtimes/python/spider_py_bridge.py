#!/usr/bin/env python3
"""Zero-dependency Python 3 TVBox spider HTTP bridge."""

import argparse
import hashlib
import importlib.util
import inspect
import json
import os
import sys
import tempfile
import types
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
DEFAULT_UA = "okhttp/3.15"
_SPIDER_CACHE = {}
_CACHE_DIR = os.path.join(tempfile.gettempdir(), "solisreel_py_spiders")


class BaseSpider:
    def getDependence(self):
        return []

    def init(self, extend=""):
        pass

    def homeContent(self, filter=False):
        return {}

    def categoryContent(self, tid, pg, filter, extend):
        return {}

    def detailContent(self, ids):
        return {}

    def searchContent(self, key, quick=False, pg="1"):
        return {}

    def playerContent(self, flag, id, vipFlags=None):
        return {}

    def localProxy(self, param):
        return [200, "video/MP2T", "", {}]

    def fetch(self, url, headers=None, method="GET", data=None, timeout=15):
        req_headers = {"User-Agent": DEFAULT_UA}
        if headers:
            req_headers.update(headers)
        body = None
        if data is not None:
            body = data.encode("utf-8") if isinstance(data, str) else data
        req = urllib.request.Request(url, data=body, headers=req_headers, method=method)
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return resp.read().decode("utf-8", errors="replace")


def _inject_base_spider_module():
    base_pkg = sys.modules.get("base")
    if base_pkg is None:
        base_pkg = types.ModuleType("base")
        sys.modules["base"] = base_pkg
    spider_mod = types.ModuleType("base.spider")
    spider_mod.Spider = BaseSpider
    base_pkg.spider = spider_mod
    sys.modules["base.spider"] = spider_mod


_inject_base_spider_module()

def _resolve_spider_path(api):
    if api.startswith("http://") or api.startswith("https://"):
        os.makedirs(_CACHE_DIR, exist_ok=True)
        digest = hashlib.sha256(api.encode("utf-8")).hexdigest()[:24]
        cached_path = os.path.join(_CACHE_DIR, f"{digest}.py")
        if not os.path.exists(cached_path):
            req = urllib.request.Request(api, headers={"User-Agent": DEFAULT_UA})
            with urllib.request.urlopen(req, timeout=20) as resp:
                content = resp.read()
            with open(cached_path, "wb") as f:
                f.write(content)
        return cached_path
    return api


def _load_spider_instance(site_id, api, ext):
    cache_key = f"{site_id}::{api}"
    if cache_key in _SPIDER_CACHE:
        return _SPIDER_CACHE[cache_key]

    file_path = _resolve_spider_path(api)
    mod_name = "spider_" + hashlib.sha256(cache_key.encode("utf-8")).hexdigest()[:16]
    spec = importlib.util.spec_from_file_location(mod_name, file_path)
    if spec is None or spec.loader is None:
        raise RuntimeError(f"Failed to load spider spec from {file_path}")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)

    spider_cls = None
    for _, obj in inspect.getmembers(mod, inspect.isclass):
        if issubclass(obj, BaseSpider) and obj is not BaseSpider:
            spider_cls = obj
            break
    if spider_cls is None:
        raise RuntimeError(f"No Spider subclass found in {api}")

    inst = spider_cls()
    inst.init(ext or "")
    _SPIDER_CACHE[cache_key] = inst
    return inst


def _normalize_result(res):
    if res is None:
        return {}
    if isinstance(res, dict):
        return res
    if isinstance(res, str):
        text = res.strip()
        if not text:
            return {}
        return json.loads(text)
    return {"data": res}


def _invoke_spider(payload):
    action = payload.get("action", "")
    site_id = str(payload.get("site_id", ""))
    api = str(payload.get("api", ""))
    ext = payload.get("ext", "")
    params = payload.get("params") or {}

    if not api:
        raise ValueError("Missing 'api' field")

    inst = _load_spider_instance(site_id, api, ext)

    if action in ("home", "homeContent"):
        res = inst.homeContent(True)
    elif action in ("category", "categoryContent"):
        tid = str(params.get("tid", ""))
        pg = str(params.get("pg", "1"))
        flt = bool(params.get("filter", True))
        extend = params.get("extend", {})
        res = inst.categoryContent(tid, pg, flt, extend)
    elif action in ("detail", "detailContent"):
        ids = params.get("ids", params.get("id", ""))
        id_list = [str(x) for x in ids] if isinstance(ids, list) else [str(ids)]
        res = inst.detailContent(id_list)
    elif action in ("search", "searchContent"):
        wd = str(params.get("wd", params.get("key", "")))
        quick = bool(params.get("quick", False))
        res = inst.searchContent(wd, quick)
    elif action in ("player", "playerContent"):
        flag = str(params.get("flag", ""))
        vid = str(params.get("id", ""))
        res = inst.playerContent(flag, vid, [])
    else:
        raise ValueError(f"Unsupported action: {action}")

    return _normalize_result(res)


class BridgeHandler(BaseHTTPRequestHandler):
    def _send_json(self, status_code, data):
        body = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(status_code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path == "/health":
            self._send_json(
                200,
                {
                    "ok": True,
                    "kind": "python",
                    "version": sys.version.split()[0],
                },
            )
        else:
            self._send_json(404, {"error": "Not found"})

    def do_POST(self):
        if self.path != "/spider/invoke":
            self._send_json(404, {"error": "Not found"})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            raw = self.rfile.read(length) if length > 0 else b"{}"
            payload = json.loads(raw.decode("utf-8"))
            result = _invoke_spider(payload)
            self._send_json(200, result)
        except Exception as e:
            self._send_json(500, {"error": str(e)})


def main():
    parser = argparse.ArgumentParser(description="Python TVBox Spider Bridge")
    parser.add_argument("--port", type=int, default=19803, help="Listen port")
    args = parser.parse_args()
    server = ThreadingHTTPServer(("127.0.0.1", args.port), BridgeHandler)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
