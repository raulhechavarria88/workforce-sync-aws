#!/usr/bin/env bash
# Simulates an S3 upload against the local docker-compose stack:
# copies the CSV into ./local-data/<bucket>/ and publishes the matching S3 event to ElasticMQ.
#
# Usage: scripts/local-import.sh <csv-file> [bucket]
set -euo pipefail

if [[ $# -lt 1 || $# -gt 2 ]]; then
  echo "Usage: $0 <csv-file> [bucket]" >&2
  exit 1
fi

file="$1"
bucket="${2:-inbound}"
queue_url="${QUEUE_URL:-http://localhost:9324/000000000000/employee-file-events}"
root="$(cd "$(dirname "$0")/.." && pwd)"
key="$(basename "$file")"

if [[ ! -f "$file" ]]; then
  echo "File not found: $file" >&2
  exit 1
fi
if [[ ! "$key" =~ ^[A-Za-z0-9._-]+$ ]]; then
  echo "Use a file name with only letters, digits, '.', '_' or '-' so the key needs no URL encoding" >&2
  exit 1
fi

mkdir -p "$root/local-data/$bucket"
cp "$file" "$root/local-data/$bucket/$key"
etag="$(md5sum "$root/local-data/$bucket/$key" | cut -d' ' -f1)"

body=$(printf '{"Records":[{"eventName":"ObjectCreated:Put","s3":{"bucket":{"name":"%s"},"object":{"key":"%s","eTag":"%s"}}}]}' \
  "$bucket" "$key" "$etag")

curl --fail --silent --show-error "$queue_url" \
  --data-urlencode "Action=SendMessage" \
  --data-urlencode "MessageBody=$body" > /dev/null

echo "Queued s3://$bucket/$key (etag $etag)"
