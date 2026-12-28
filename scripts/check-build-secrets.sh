#!/usr/bin/env bash
# TC-111 (NFR-001): builds the application image, takes the jar out of it and scans it. Needs Docker only.
# Usage: scripts/check-build-secrets.sh            (build and scan)
#        scripts/check-build-secrets.sh <app.jar>  (scan a given jar)
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1

work="$(mktemp -d ./.secret-scan.XXXXXX)"
container=""
cleanup() {
  [ -n "$container" ] && docker rm "$container" >/dev/null
  rm -rf "$work"
}
trap cleanup EXIT

if [ $# -ge 1 ]; then
  cp "$1" "$work/app.jar"
else
  image="devflow-secret-scan"
  docker build -q -f infrastructure/docker/Dockerfile -t "$image" . >/dev/null
  container="$(docker create "$image")"
  docker cp "$container:/app/app.jar" "$work/app.jar"
fi

here="$(pwd -W 2>/dev/null || pwd)"
docker run --rm --network none \
  -v "$here/$work:/work:ro" -v "$here/scripts:/scripts:ro" -v "$here/.env.example:/env.example:ro" \
  node:24.24-alpine node /scripts/check-build-secrets.mjs /work/app.jar /env.example
