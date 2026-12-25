#!/usr/bin/env python3
"""Publishes the pages in web/ on Firebase Hosting and sends /api to the application on Cloud Run.

    python ops/deploy/google/hosting.py PROJECT SITE [--service app] [--region asia-south1]

Uses the account that gcloud is signed in to. Standard library only. The headers are those the application sends itself;
a test compares them (HostedServiceTest). Answers of the application keep their own "never store" instruction, so the
caching rule must not name /api.
"""
import argparse
import gzip
import hashlib
import json
import pathlib
import shutil
import subprocess
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[3]
API = "https://firebasehosting.googleapis.com/v1beta1/"
SKIP = {"README.md"}
PAGES = ["/", "/read", "/css/**", "/js/**", "/images/**", "/fonts/**"]


def main():
    options = argparse.ArgumentParser()
    options.add_argument("project")
    options.add_argument("site")
    options.add_argument("--service", default="app")
    options.add_argument("--region", default="asia-south1")
    o = options.parse_args()
    token = subprocess.run([shutil.which("gcloud"), "auth", "print-access-token"], check=True, capture_output=True,
                           text=True).stdout.strip()

    def call(method, url, body=None, kind="application/json"):
        data = json.dumps(body).encode() if isinstance(body, dict) else body
        request = urllib.request.Request(url, data=data, method=method, headers={
            "Authorization": "Bearer " + token, "x-goog-user-project": o.project, "Content-Type": kind})
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.loads(response.read() or b"{}")
        except urllib.error.HTTPError as e:
            raise SystemExit(f"{method} {url.split('?')[0]}: {e.code} {e.read().decode()[:800]}") from None

    headers = json.loads((pathlib.Path(__file__).with_name("headers.json")).read_text(encoding="utf-8"))
    files, contents = {}, {}
    pages = {"/" + p.relative_to(ROOT / "web").as_posix(): p for p in sorted((ROOT / "web").rglob("*"))
             if p.is_file() and p.name not in SKIP}
    # The build puts the sample next to the pages in the same way (platform/app/build.gradle.kts).
    pages["/sample/health-policy.pdf"] = ROOT / "data" / "samples" / "documents" / "health-policy.pdf"
    for name, path in pages.items():
        packed = gzip.compress(path.read_bytes(), mtime=0)
        digest = hashlib.sha256(packed).hexdigest()
        files["/404.html" if name == "/error/404.html" else name] = digest
        contents[digest] = packed

    version = call("POST", f"{API}sites/{o.site}/versions", {"config": {
        "cleanUrls": True,
        "trailingSlashBehavior": "REMOVE",
        "headers": [{"glob": "**", "headers": headers}]
        + [{"glob": page, "headers": {"Cache-Control": "no-cache"}} for page in PAGES],
        "rewrites": [{"glob": "/api/**", "run": {"serviceId": o.service, "region": o.region}}],
    }})["name"]
    wanted = call("POST", f"{API}{version}:populateFiles", {"files": files})
    for digest in wanted.get("uploadRequiredHashes", []):
        call("POST", f"{wanted['uploadUrl']}/{digest}", contents[digest], "application/octet-stream")
    call("PATCH", f"{API}{version}?updateMask=status", {"status": "FINALIZED"})
    call("POST", f"{API}sites/{o.site}/releases?versionName={version}", {})
    print(f"published {len(files)} files: https://{o.site}.web.app")


if __name__ == "__main__":
    main()
