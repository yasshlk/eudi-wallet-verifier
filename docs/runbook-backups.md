# Runbook: Database Backups & Recovery

## Overview

| Parameter | Value |
|-----------|-------|
| RPO | 24 hours (nightly at 03:00 UTC) |
| RTO | ~30 minutes |
| Storage | S3-compatible (AWS, Backblaze B2, OVH, Hetzner) |
| Script | `infra/scripts/backup-pg.sh` |

---

## 1. RPO / RTO Details

**RPO = 24 hours.** Backups run nightly at 03:00 UTC via cron. In the worst case, the last 24 hours of data are lost after a total VPS failure.

**RTO ≈ 30 minutes.** Estimated time from detecting total failure to a restored database accepting connections: ~10 min to provision a new VPS and install Docker, ~10 min to pull the backup from S3 and restore, ~10 min smoke test.

---

## 2. List Available Backups

```bash
# Source the env file first
set -a; source /opt/eudi-wallet/.env; set +a

aws --endpoint-url "${BACKUP_S3_ENDPOINT}" \
  s3 ls "s3://${BACKUP_S3_BUCKET}/postgres/" \
  --human-readable --summarize
```

---

## 3. Trigger a Manual Backup

```bash
# Source env and run the backup script directly
set -a; source /opt/eudi-wallet/.env; set +a
/opt/eudi-wallet/infra/scripts/backup-pg.sh
```

Verify the last log line reads `[backup] success:`.

---

## 4. Full Restore Procedure

**Prerequisites:** AWS CLI installed, env vars set, Docker running.

```bash
# 1. Source the environment
set -a; source /opt/eudi-wallet/.env; set +a

# 2. List available backups and pick a timestamp
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" \
  s3 ls "s3://${BACKUP_S3_BUCKET}/postgres/"

# 3. Run the restore script with the chosen timestamp
/opt/eudi-wallet/infra/scripts/restore-pg.sh 20260425T030000Z
```

The script will:
1. Download the compressed dump to `/tmp/`
2. Prompt you to type the database name to confirm destruction of current data
3. Stop `eudi-api-gateway`, terminate all DB connections, drop and recreate the database
4. Pipe the dump into the fresh database
5. Restart `eudi-api-gateway`

**Post-restore verification:**

```bash
docker logs eudi-api-gateway --tail 50
curl -sf http://localhost:8080/actuator/health | python3 -m json.tool
```

---

## 5. Monthly Restore Test (Scratch DB)

Run monthly to confirm backups are actually restorable without touching production.

```bash
# Source env
set -a; source /opt/eudi-wallet/.env; set +a

# Pick last backup timestamp
LATEST=$(aws --endpoint-url "${BACKUP_S3_ENDPOINT}" \
  s3 ls "s3://${BACKUP_S3_BUCKET}/postgres/" \
  | sort | tail -1 | awk '{print $4}' | sed 's|postgres/||;s|\.sql\.gz||')

# Download backup
LOCAL="/tmp/restore-test-${LATEST}.sql.gz"
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp \
  "s3://${BACKUP_S3_BUCKET}/postgres/${LATEST}.sql.gz" "${LOCAL}"

# Restore into a scratch database (non-destructive)
docker exec eudi-postgres psql -U "${POSTGRES_USER}" -d postgres \
  -c "DROP DATABASE IF EXISTS eudi_restore_test;" \
  -c "CREATE DATABASE eudi_restore_test;"

gunzip -c "${LOCAL}" \
  | docker exec -i eudi-postgres psql -U "${POSTGRES_USER}" -d eudi_restore_test -q

# Spot-check: count tenants
docker exec eudi-postgres psql -U "${POSTGRES_USER}" -d eudi_restore_test \
  -c "SELECT count(*) AS tenant_count FROM tenants;"

# Clean up
docker exec eudi-postgres psql -U "${POSTGRES_USER}" -d postgres \
  -c "DROP DATABASE eudi_restore_test;"
rm -f "${LOCAL}"

echo "Monthly restore test PASSED"
```

Record the result in your ops log.

---

## 6. S3 Lifecycle Recommendation

Configure the following lifecycle policy on the `eudi-backups` bucket:

| Age | Storage Class | Action |
|-----|--------------|--------|
| 0–30 days | Standard-IA | Keep (applied at upload time) |
| 30–90 days | Standard-IA → Glacier Instant Retrieval | Transition |
| 90 days–1 year | Glacier Instant Retrieval | Keep |
| > 1 year | — | Delete |

**AWS CLI example:**

```bash
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3api put-bucket-lifecycle-configuration \
  --bucket "${BACKUP_S3_BUCKET}" \
  --lifecycle-configuration '{
    "Rules": [{
      "ID": "eudi-backup-rotation",
      "Status": "Enabled",
      "Filter": {"Prefix": "postgres/"},
      "Transitions": [
        {"Days": 30, "StorageClass": "GLACIER_IR"}
      ],
      "Expiration": {"Days": 365}
    }]
  }'
```

Adjust `StorageClass` to `DEEP_ARCHIVE` or provider-equivalent for Backblaze B2/OVH/Hetzner.

---

## 7. On-Call Alert: Backup Failure

**Trigger:** No `[backup] success:` line in `/var/log/eudi-backup.log` within the last 25 hours.

**Prometheus alerting rule** (add to `infra/monitoring/prometheus-rules.yaml`):

```yaml
- alert: EudiBackupMissing
  expr: (time() - file_mtime("/var/log/eudi-backup.log")) > 90000
  for: 5m
  labels:
    severity: critical
  annotations:
    summary: "EUDI nightly backup has not run in >25h"
    description: "Last modification of /var/log/eudi-backup.log is older than 25 hours. Check cron and S3 credentials."
```

**Manual check:**

```bash
# Last backup timestamp
grep "success:" /var/log/eudi-backup.log | tail -1

# If the log is stale, check cron
crontab -l | grep backup

# Re-run manually
set -a; source /opt/eudi-wallet/.env; set +a
/opt/eudi-wallet/infra/scripts/backup-pg.sh
```

Page on-call if the manual run also fails (likely cause: expired S3 credentials — rotate `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` in `.env` and restart nothing, cron picks up the new values on next execution).
