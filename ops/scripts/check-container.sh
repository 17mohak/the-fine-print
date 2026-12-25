#!/usr/bin/env bash
# Checks how the application container of ops/deploy/compose.yaml is confined. Run after `docker compose ... up --wait`.
set -euo pipefail
compose=(docker compose -f ops/deploy/compose.yaml)
inside() { "${compose[@]}" exec -T app "$@"; }
fail() { echo "FAILED $1"; exit 1; }

[ "$(inside id -u)" = 10001 ] || fail "runs as root"
echo "ok   runs as an ordinary user"
id=$("${compose[@]}" ps -q app)
[ "$(docker inspect --format '{{.HostConfig.ReadonlyRootfs}} {{.HostConfig.CapDrop}}' "$id")" = "true [ALL]" ] || fail "file system or privileges"
# /var/tmp is writable for everyone in the image, so only the read-only file system can refuse this.
if inside touch /var/tmp/x 2>/dev/null; then fail "can write outside /tmp"; fi
echo "ok   file system is read-only, no privileges"
out='exec 3<>/dev/tcp/1.1.1.1/443'
timeout 5 bash -c "$out" 2>/dev/null || fail "this machine has no internet, so the next check would prove nothing"
if inside timeout 5 bash -c "$out" 2>/dev/null; then fail "can reach the internet"; fi
echo "ok   no way out to the internet, while this machine has one"
[ -z "$(inside find /tmp -type f -not -path '*/tomcat*' -not -path '*/hsperfdata*')" ] || { inside find /tmp -type f; fail "files left in /tmp"; }
echo "ok   nothing left in the temporary folder"
logs=$("${compose[@]}" logs app --no-color)
if grep -qiE 'aarogya|health-policy|scanned-policy|co-payment' <<<"$logs"; then fail "document content or names in the log"; fi
grep -q 'document ready' <<<"$logs" || fail "expected log lines are missing"
echo "ok   log says what happened, without content or names"
"${compose[@]}" stop -t 30 app >/dev/null 2>&1
code=$(docker inspect --format '{{.State.ExitCode}}' "$("${compose[@]}" ps -aq app)")
[ "$code" = 143 ] || fail "did not stop cleanly (exit code $code)"
echo "ok   stops cleanly"
