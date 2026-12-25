#!/usr/bin/env python3
"""Checks a running service from outside, the way a visitor uses it. Standard library only.

    python ops/scripts/smoke_test.py https://localhost --insecure --scans

--insecure accepts the certificate a local proxy makes for itself; --scans also expects text recognition.
Uses only the synthetic documents in data/samples/documents.
"""
import argparse
import http.cookiejar
import json
import pathlib
import ssl
import sys
import time
import urllib.error
import urllib.request

SAMPLES = pathlib.Path(__file__).resolve().parents[2] / "data" / "samples" / "documents"


class Visitor:
    def __init__(self, base, context):
        self.base = base
        self.opener = urllib.request.build_opener(
            urllib.request.HTTPSHandler(context=context),
            urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def ask(self, method, path, body=None, kind="application/json", **headers):
        request = urllib.request.Request(self.base + path, data=body, method=method)
        request.add_header("X-Fine-Print", "1")
        if body is not None:
            request.add_header("Content-Type", kind)
        for name, value in headers.items():
            request.add_header(name.replace("_", "-"), value)
        try:
            with self.opener.open(request, timeout=60) as response:
                return response.status, response.headers, response.read()
        except urllib.error.HTTPError as e:
            return e.code, e.headers, e.read()

    def add(self, name):
        status, _, body = self.ask("POST", "/api/v1/documents", (SAMPLES / name).read_bytes(), "application/pdf",
                                   X_File_Name=name)
        assert status == 202, f"upload of {name}: {status} {body[:300]}"
        path = "/api/v1/documents/" + json.loads(body)["id"]
        for _ in range(240):
            state = json.loads(self.ask("GET", path)[2])
            if state["stage"] in ("READY", "FAILED"):
                return path, state
            time.sleep(0.5)
        raise AssertionError(f"{name} was not read in time")


def main():
    options = argparse.ArgumentParser()
    options.add_argument("base")
    options.add_argument("--insecure", action="store_true")
    options.add_argument("--scans", action="store_true")
    o = options.parse_args()
    context = ssl.create_default_context()
    if o.insecure:
        context.check_hostname = False
        context.verify_mode = ssl.CERT_NONE
    me, other = Visitor(o.base.rstrip("/"), context), Visitor(o.base.rstrip("/"), context)

    def passed(what):
        print("ok  ", what, flush=True)

    status, headers, body = me.ask("GET", "/")
    assert status == 200 and b"They wrote the" in body and "default-src 'none'" in headers["Content-Security-Policy"]
    assert me.ask("GET", "/read")[0] == 200
    status, _, body = me.ask("GET", "/sample/health-policy.pdf")
    assert status == 200 and body == (SAMPLES / "health-policy.pdf").read_bytes(), f"sample policy: {status}"
    assert me.ask("GET", "/no-such-page")[0] == 404
    passed("pages and the sample policy are served, with the content policy")

    path, state = me.add("health-policy.pdf")
    assert state["stage"] == "READY", state
    report = json.loads(me.ask("GET", path + "/analysis")[2])
    assert report["kind"]["id"] and len(report["findings"]) > 30, len(report["findings"])
    assert all(f["evidence"]["verified"] for f in report["findings"])
    passed(f"a policy is read: {len(report['findings'])} findings, all with verified quotations")

    status, headers, image = me.ask("GET", path + "/pages/1/image")
    assert status == 200 and image.startswith(b"\x89PNG")
    passed("a page is drawn")

    assert other.ask("GET", path + "/content")[0] == 404
    passed("another visitor cannot reach it")

    status, _, body = me.ask("DELETE", path, Origin="https://elsewhere.example")
    assert status == 403, status
    passed("a request from another site is refused")

    assert me.ask("DELETE", path)[0] == 204 and me.ask("GET", path)[0] == 404
    passed("a removed document is gone")

    if o.scans:
        assert json.loads(me.ask("GET", "/api/v1/workspace")[2])["readsScans"]
        # Hindi recognition works but is not reliable: on this page "महीने की" (months) comes out as Latin letters.
        # docs/SUPPORTED_DOCUMENTS.md says so. These are phrases it does read.
        for name, words in (("scanned-policy.pdf", ["co-payment of 20%", "Expenses for cosmetic or plastic surgery"]),
                            ("scanned-hindi.pdf", ["स्वास्थ्य बीमा पॉलिसी", "अस्पताल में भर्ती", "24 घंटे"])):
            path, state = me.add(name)
            assert state["stage"] == "READY", state
            content = json.loads(me.ask("GET", path + "/content")[2])
            text = "\n".join(b["text"] for c in content["clauses"] for b in c["blocks"])
            assert all(p["source"] == "OCR" for p in content["pages"]), content["pages"]
            for expected in words:
                assert expected in text, f"{expected!r} not in: {text[:1500]}"
            report = json.loads(me.ask("GET", path + "/analysis")[2])
            assert all(f["evidence"]["recognisedFromImage"] for f in report["findings"])
            passed(f"{name}: {len(text)} characters recognised, {len(report['findings'])} findings, all marked as such")
    assert me.ask("DELETE", "/api/v1/workspace")[0] == 204
    passed("the session ends")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as failure:
        sys.exit(f"FAILED {failure}")
