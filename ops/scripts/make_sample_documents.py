"""Prints data/samples/documents/src/*.html to PDF with an installed Chrome or Chromium. Standard library only."""
import pathlib, shutil, subprocess, sys, tempfile

ROOT = pathlib.Path(__file__).resolve().parents[2] / "data" / "samples" / "documents"
CANDIDATES = ["google-chrome", "chromium", "chromium-browser", "chrome",
              r"C:\Program Files\Google\Chrome\Application\chrome.exe",
              "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"]


def main() -> int:
    chrome = next((c for c in CANDIDATES if shutil.which(c) or pathlib.Path(c).exists()), None)
    if chrome is None:
        print("No Chrome or Chromium found", file=sys.stderr)
        return 1
    for source in sorted((ROOT / "src").glob("*.html")):
        target = ROOT / f"{source.stem}.pdf"
        with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as profile:
            subprocess.run([chrome, "--headless=new", "--disable-gpu", f"--user-data-dir={profile}",
                            "--allow-file-access-from-files", "--no-pdf-header-footer", f"--print-to-pdf={target}",
                            source.as_uri()], check=True, timeout=60, stderr=subprocess.DEVNULL)
        print(target.name, target.stat().st_size, "bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
