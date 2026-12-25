# Deployment

> **Before you open it to others:** there has been no independent security review and no legal or privacy review for
> India, and accuracy on real policies has not been measured. The owner has put an early version online knowing this
> (D-35 in the [decision log](DECISION_LOG.md)); the site says so where people add a file.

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

## On Google Cloud: how thefineprint.web.app runs

- **Firebase Hosting** serves the pages from `web/` and passes `/api` on.
- **Cloud Run** in Mumbai runs the container: one instance at most, because documents live in its memory, and none when
  nobody visits. The first visitor after a pause waits some seconds, and the page says so.
- The application's network has no way out, neither to the internet nor to Google's own services. Its service identity
  may only read the build source, push to this one image repository and write logs, which the build needs; from inside
  that network it cannot use them.
- Google's own request log, which holds addresses and document numbers, is switched off for the service.

To publish a new version, commit it, sign in with `gcloud auth login`, and run:

```bash
bash ops/deploy/google/deploy.sh thefineprint-web thefineprint
```

It builds the image, starts it, publishes the pages and runs the smoke test. Open documents are erased by an update.

One-time steps for a new project: link billing; enable the services `run`, `cloudbuild`, `artifactregistry`, `firebase`,
`firebasehosting` and `compute`; add Firebase and create the site; create the image repository `app`; create the network
`sealed` with the subnet `sealed-asia-south1`, without Cloud NAT and without Private Google Access; take the Editor role
from the default compute service account and give it instead Storage Object Viewer on the build bucket, Artifact Registry
Writer on `app`, and Logs Writer; exclude the log `run.googleapis.com/requests` from the `_Default` sink.

Limits to know: someone who calls the Cloud Run address directly can pretend to have another address and so avoid the
per-visitor limits; the limits on size, memory and simultaneous work still hold. An idle instance may be stopped after
about 15 minutes, which erases documents earlier than the 30 minutes.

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
