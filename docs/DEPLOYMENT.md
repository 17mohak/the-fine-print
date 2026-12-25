# Deployment

> **This release should not be offered to the public yet.** An independent security review, a legal and privacy review
> for India, and accuracy measured on real policies are outstanding. Use this to run it for yourself or a small group who
> know that.

## With Docker

Needs Docker with Compose 2.24 or later, about 3.5 GB of free memory and two processor cores.

```bash
cp ops/deploy/.env.example ops/deploy/.env
docker compose -f ops/deploy/compose.yaml up -d --build --wait
python3 ops/scripts/smoke_test.py https://localhost --insecure --scans
```

Open <https://localhost>. The browser warns about the certificate because the proxy made it itself.

It starts two containers:

- **app**: the application, the document worker and Tesseract. Ordinary user, read-only file system, no privileges, no
  swap, and only an internal network without a way out.
- **proxy**: Caddy, for https and the size limit.

`bash ops/scripts/check-container.sh` checks the confinement and **stops the application** to see that it ends cleanly;
start it again afterwards.

### On a server

1. Point a domain at the server and open ports 80 and 443.
2. In `ops/deploy/.env` set `SITE_ADDRESS=https://your.domain` and `BIND_ADDRESS=0.0.0.0`. Caddy obtains a certificate.
3. Restrict who can reach it (firewall, VPN or a login in the proxy) until the reviews above are done.
4. Turn off swap, core dumps and memory snapshots on the host: they could write documents to a disk.
5. Start it, then run the smoke test without `--insecure`.

## Without Docker

```bash
./gradlew :platform:app:bootJar :doc-worker:installDist
FINEPRINT_WORKER_LIBRARIES=doc-worker/build/install/doc-worker/lib java -Xmx1g -jar platform/app/build/libs/app-0.1.0.jar
```

Only for your own computer: the worker is then not cut off from files and network. Scans need Tesseract and
`FINEPRINT_OCR_EXECUTABLE`.

## Running it

| | |
|---|---|
| Is it alive? | `/actuator/health/liveness` |
| Can it take work? | `/actuator/health/readiness`; down if the document worker is missing |
| Logs | Standard output, one line per event with a request number that error messages also show |
| Stopping | Finishes running requests for up to 20 seconds. Open documents are erased |
| Updating | Build and start the new version. Visitors must add their document again |
| Backups | Nothing to back up |
| More load | More memory and `FINEPRINT_WORKER_CONCURRENCY`. Not more instances: they do not share documents |

The smoke test uses only the synthetic samples and can be run against a live service at any time.
