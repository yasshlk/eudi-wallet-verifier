#!/usr/bin/env bash
# Restore Postgres from S3 backup
# Usage: ./restore-pg.sh <timestamp>
# Required env: POSTGRES_USER, POSTGRES_DB,
#               BACKUP_S3_BUCKET, BACKUP_S3_ENDPOINT, AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY
#
# Copyright (c) 2025 EUDI Wallet Verifier. All rights reserved.
# Proprietary and confidential.

set -euo pipefail

TIMESTAMP="${1:?Usage: $0 <timestamp>  (e.g. 20260425T030000Z)}"
BACKUP_KEY="postgres/${TIMESTAMP}.sql.gz"
LOCAL_FILE="/tmp/restore-${TIMESTAMP}.sql.gz"

echo "[restore] listing recent backups..."
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 ls "s3://${BACKUP_S3_BUCKET}/postgres/" | tail -10

echo "[restore] downloading ${BACKUP_KEY}..."
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp \
  "s3://${BACKUP_S3_BUCKET}/${BACKUP_KEY}" "${LOCAL_FILE}"

echo ""
echo "[restore] WARNING: This will DROP and recreate '${POSTGRES_DB}'. All current data will be lost."
read -rp "Type the database name to confirm (${POSTGRES_DB}): " CONFIRM
[ "${CONFIRM}" = "${POSTGRES_DB}" ] || { echo "Aborted."; exit 1; }

echo "[restore] stopping api-gateway..."
docker stop eudi-api-gateway || true

docker exec eudi-postgres psql -U "${POSTGRES_USER}" -d postgres \
  -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname='${POSTGRES_DB}';" \
  -c "DROP DATABASE IF EXISTS ${POSTGRES_DB};" \
  -c "CREATE DATABASE ${POSTGRES_DB};"

gunzip -c "${LOCAL_FILE}" \
  | docker exec -i eudi-postgres psql -U "${POSTGRES_USER}" -d "${POSTGRES_DB}" -q

rm -f "${LOCAL_FILE}"

docker start eudi-api-gateway
echo "[restore] complete. Verify: docker logs eudi-api-gateway --tail 50"
