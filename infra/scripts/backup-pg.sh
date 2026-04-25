#!/usr/bin/env bash
# Copyright (C) 2024 EUDI Wallet Verifier — Proprietary and Confidential
# Nightly Postgres backup → S3-compatible storage
# Required env: POSTGRES_USER, POSTGRES_PASSWORD, POSTGRES_DB,
#               BACKUP_S3_BUCKET, BACKUP_S3_ENDPOINT, AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY

set -euo pipefail

: "${POSTGRES_USER:?POSTGRES_USER must be set}"
: "${POSTGRES_DB:?POSTGRES_DB must be set}"
: "${BACKUP_S3_BUCKET:?BACKUP_S3_BUCKET must be set}"
: "${BACKUP_S3_ENDPOINT:?BACKUP_S3_ENDPOINT must be set}"
: "${AWS_ACCESS_KEY_ID:?AWS_ACCESS_KEY_ID must be set}"
: "${AWS_SECRET_ACCESS_KEY:?AWS_SECRET_ACCESS_KEY must be set}"

TIMESTAMP=$(date -u +%Y%m%dT%H%M%SZ)
BACKUP_FILE="/tmp/eudi-${POSTGRES_DB}-${TIMESTAMP}.sql.gz"

echo "[backup] starting ${POSTGRES_DB} dump at ${TIMESTAMP}..."
docker exec eudi-postgres pg_dump \
  -U "${POSTGRES_USER}" \
  -d "${POSTGRES_DB}" \
  --no-owner --no-acl \
  | gzip -9 > "${BACKUP_FILE}"

SIZE=$(du -h "${BACKUP_FILE}" | cut -f1)
echo "[backup] dump size: ${SIZE}"

echo "[backup] uploading to s3://${BACKUP_S3_BUCKET}/postgres/${TIMESTAMP}.sql.gz"
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp "${BACKUP_FILE}" \
  "s3://${BACKUP_S3_BUCKET}/postgres/${TIMESTAMP}.sql.gz" \
  --storage-class STANDARD_IA \
  --no-progress

# Verify upload
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 ls \
  "s3://${BACKUP_S3_BUCKET}/postgres/${TIMESTAMP}.sql.gz" \
  | grep -q "${TIMESTAMP}" \
  || { echo "[backup] UPLOAD VERIFICATION FAILED"; rm -f "${BACKUP_FILE}"; exit 1; }

rm -f "${BACKUP_FILE}"
echo "[backup] success: ${TIMESTAMP} (${SIZE})"
