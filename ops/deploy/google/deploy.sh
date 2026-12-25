#!/usr/bin/env bash
# Builds the container on Google Cloud, runs it on Cloud Run, and publishes the pages on Firebase Hosting.
#
#   bash ops/deploy/google/deploy.sh PROJECT SITE
#
# The project must exist, with billing and Firebase; docs/DEPLOYMENT.md lists the one-time steps.
set -euo pipefail
export MSYS2_ARG_CONV_EXCL=--startup-probe # Git Bash on Windows would rewrite the path in it
project=${1:?project} site=${2:?site} region=asia-south1
image="$region-docker.pkg.dev/$project/app/app:$(git rev-parse --short=12 HEAD)"
[ -z "$(git status --porcelain)" ] || { echo "commit first: the image is named after the commit"; exit 1; }

gcloud builds submit --project "$project" --region "$region" --tag "$image" --timeout 15m .

# One instance only, because documents live in its memory. It sleeps when nobody visits.
# CPU stays on between requests, because PDFs are read after the upload has been answered.
# All its traffic goes into a network without a way out to the internet.
gcloud run deploy app --project "$project" --region "$region" --image "$image" \
  --min-instances 0 --max-instances 1 --concurrency 200 --cpu 2 --memory 3Gi --no-cpu-throttling --cpu-boost \
  --execution-environment gen2 --timeout 120 --allow-unauthenticated \
  --network sealed --subnet "sealed-$region" --vpc-egress all-traffic \
  --startup-probe="httpGet.path=/actuator/health/readiness,periodSeconds=1,failureThreshold=90,timeoutSeconds=1" \
  --set-env-vars "^;^FINEPRINT_SECURE_COOKIES=true;FINEPRINT_COOKIE_NAME=__session;FINEPRINT_PUBLIC_ADDRESS=https://$site.web.app;FINEPRINT_HOSTED_BY=Google Cloud in Mumbai;FINEPRINT_REQUESTS_ADDRESS_HEADER=Fastly-Client-IP"

"${PYTHON:-python3}" ops/deploy/google/hosting.py "$project" "$site" --service app --region "$region"
# A new version, and above all a new address, takes a moment to reach Google's servers near you.
for _ in $(seq 30); do curl -sf -o /dev/null "https://$site.web.app/" && break; sleep 5; done
"${PYTHON:-python3}" ops/scripts/smoke_test.py "https://$site.web.app" --scans
