# EUDI Wallet Verifier — Incident Playbooks

> Related: [runbook.md](runbook.md) · [runbook-rotation.md](runbook-rotation.md) · [runbook-backups.md](runbook-backups.md)

---

## 1. API Down (5xx > 1% for 5 min) {#1-api-down}

**Detection:** Alert `HighErrorRateCritical` fires in Grafana/Alertmanager; Sentry `500` spike; customer report.

**Diagnose**
```bash
# Container status
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml ps"

# API health
curl -fsS https://$DOMAIN/actuator/health | jq

# Last 100 lines of api-gateway logs
ssh root@$VPS_HOST "docker logs eudi-api-gateway --tail 100"

# DB connection health
ssh root@$VPS_HOST "docker exec eudi-postgres pg_isready -U \$POSTGRES_USER -d \$POSTGRES_DB"
```

**Mitigate**
```bash
# Restart api-gateway (fastest fix if container is up but unhealthy)
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway"

# If new deploy caused the regression → rollback (see runbook.md §5)
ssh root@$VPS_HOST "sed -i 's/^VERSION=.*/VERSION=v0.1.0-mvp/' /opt/eudi-wallet/.env"
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml up -d api-gateway"
```

**Post-incident**
- Verify `HighErrorRateWarning` clears within 5 min
- Confirm `eudi-postgres` and `eudi-redis` containers are healthy
- Capture and attach `docker logs eudi-api-gateway` to post-mortem ticket

**Communication template**
```
Subject: [EUDI Verifier] Service degradation — investigating

We are aware of increased error rates on the EUDI Wallet Verifier API.
Investigation is in progress. Verification requests may fail during this window.
We will update in 30 minutes or when resolved. No data has been lost.
```

---

## 2. Database Connection Saturation

**Detection:** `HighErrorRateCritical` with `HikariPool` or `too many connections` in logs; `eudi-postgres` container `Unhealthy`.

**Diagnose**
```bash
# Active connections count
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT count(*), state FROM pg_stat_activity GROUP BY state;\""

# Max connections setting
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SHOW max_connections;\""

# Idle connections (potential leak)
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT pid, application_name, state, query_start FROM pg_stat_activity WHERE state='idle' ORDER BY query_start;\""

# HikariCP pool stats from JVM
curl -fsS https://$DOMAIN/actuator/metrics/hikaricp.connections.active | jq
```

**Mitigate**
```bash
# Terminate idle connections older than 5 minutes
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT pg_terminate_backend(pid) FROM pg_stat_activity \
    WHERE state='idle' AND query_start < now() - interval '5 minutes';\""

# Restart api-gateway to reset the HikariCP pool
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway"
```

**Post-incident**
- Check `spring.datasource.hikari.maximum-pool-size` in api-gateway config vs `max_connections` in postgres
- Add `idle_in_transaction_session_timeout = 30000` to postgres config if not set

**Communication template**
```
Subject: [EUDI Verifier] Elevated API latency — database connection issue

We identified a database connection saturation event.
API latency is elevated; some requests may time out.
We are draining idle connections and expect normal service within 10 minutes.
```

---

## 3. Quota Over-counting (Billing Dispute from Tenant)

**Detection:** Tenant raises billing dispute via email; mismatch between dashboard count and their own logs.

**Diagnose**
```bash
# Total billing events for tenant (replace TENANT_ID)
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT date_trunc('day', created_at) AS day, count(*) \
    FROM billing_events WHERE tenant_id='TENANT_ID' \
    GROUP BY day ORDER BY day;\""

# Verification sessions for same tenant
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT date_trunc('day', created_at) AS day, status, count(*) \
    FROM verification_sessions WHERE tenant_id='TENANT_ID' \
    GROUP BY day, status ORDER BY day;\""

# Check if tenant has sandbox keys (sandbox bypasses quota)
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT key_prefix, environment FROM api_keys WHERE tenant_id='TENANT_ID';\""
```

**Mitigate**
- If duplicate billing events are found, issue a manual Stripe credit via the Stripe dashboard
- If sandbox sessions were counted: confirm `SANDBOX_ENABLED=false` in `.env` for production; sandbox keys (`sk_test_`) must never increment production quota
- Reconcile `billing_events` count with Stripe usage records for the billing period

**Post-incident**
- Verify `QuotaAspect` correctly skips sandbox keys (search for `SandboxEnabled` in api-gateway logs)
- Add reconciliation query to monthly ops checklist

**Communication template**
```
Subject: [EUDI Verifier] Quota billing review — tenant TENANT_ID

We are reviewing your reported quota discrepancy for the period [DATE RANGE].
We have pulled internal usage records and will compare with your logs.
If an over-count is confirmed, a credit will be applied to your next invoice within 48 hours.
```

---

## 4. Webhook Dead-Letter Queue Growing {#4-webhook-dead-letter-queue-growing}

**Detection:** Alert `WebhookDeliveryFailureHigh` fires (> 20% failure rate for 10 min); tenant reports missing events.

**Diagnose**
```bash
# Failed webhook deliveries (last 50)
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT tenant_id, webhook_url, attempt_count, last_error, created_at \
    FROM webhook_deliveries WHERE status='FAILED' ORDER BY created_at DESC LIMIT 50;\""

# Check if target URL is reachable from the VPS
ssh root@$VPS_HOST "curl -fsS --max-time 5 https://TENANT_WEBHOOK_URL || echo 'UNREACHABLE'"

# api-gateway webhook logs
ssh root@$VPS_HOST "docker logs eudi-api-gateway --tail 200 | grep -i webhook"
```

**Mitigate**
```bash
# If URL is blocked by SSRF guard (RFC-1918 or metadata range), notify tenant to use a public endpoint
# If URL is temporarily unreachable, the 5-retry backoff will continue; no manual action needed

# To reset failed deliveries for retry (use with care — re-triggers all failed events for a tenant)
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"UPDATE webhook_deliveries SET status='PENDING', attempt_count=0 \
    WHERE status='FAILED' AND tenant_id='TENANT_ID';\""
```

**Post-incident**
- Confirm tenant's webhook receiver returns HTTP 2xx
- Verify SSRF blocklist is not flagging a legitimate endpoint

**Communication template**
```
Subject: [EUDI Verifier] Webhook delivery issues — tenant TENANT_ID

We detected a high webhook delivery failure rate for your account.
Your endpoint [URL] is returning errors or is unreachable.
Please verify your webhook receiver and we will retry pending deliveries once it is restored.
```

---

## 5. LOTL Feed Unreachable > 4h {#5-lotl-feed-unreachable}

**Detection:** Alert `TrustListStale` fires (`eudi_trust_list_age_seconds > 86400`); api-gateway logs `LOTL fetch failed`.

**Diagnose**
```bash
# Check LOTL endpoint reachability from VPS
ssh root@$VPS_HOST "curl -fsS --max-time 10 https://ec.europa.eu/tools/lotl/eu-lotl.xml -o /dev/null -w '%{http_code}'"

# Trust list last update from actuator
curl -fsS https://$DOMAIN/actuator/health | jq '.components.trustList'

# api-gateway logs for trust list errors
ssh root@$VPS_HOST "docker logs eudi-api-gateway --tail 200 | grep -i 'trust\|lotl'"
```

**Mitigate**
- Fallback entries for France, Germany, and Italy are loaded automatically — verifications against those issuers continue working
- If the EC LOTL is down, no action is needed beyond monitoring; the fallback covers most French bank use cases
- If the feed has been unreachable > 24h and the trust list age exceeds the threshold, consider temporarily increasing `TRUST_LIST_REFRESH_INTERVAL_MS` to avoid log spam:
```bash
ssh root@$VPS_HOST "sed -i 's/^TRUST_LIST_REFRESH_INTERVAL_MS=.*/TRUST_LIST_REFRESH_INTERVAL_MS=7200000/' /opt/eudi-wallet/.env"
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway"
```

**Post-incident**
- Confirm `TRUST_LIST_REFRESH_INTERVAL_MS` is restored to `3600000` after EC feed recovers
- Monitor alert `TrustListStale` clears within one refresh cycle

**Communication template**
```
Subject: [EUDI Verifier] EU Trust List feed degraded — verifications continue

The EU Commission LOTL feed is currently unreachable.
Verifications against FR, DE, and IT issuers continue via our cached fallback entries.
We are monitoring the EC feed and will notify if verification scope is impacted.
```

---

## 6. Suspected Security Incident (Unusual Auth Pattern / Brute Force)

**Detection:** Sentry auth exception spike; tenant reports unauthorized API usage; Grafana shows unusual geographic distribution of 401s.

**Diagnose**
```bash
# Recent 401/403 counts by IP from nginx
ssh root@$VPS_HOST "docker logs eudi-nginx --tail 500 | grep ' 401 \| 403 ' | awk '{print $1}' | sort | uniq -c | sort -rn | head 20"

# Rapid API key attempts for a tenant (replace TENANT_ID)
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT date_trunc('minute', created_at) AS minute, count(*) \
    FROM verification_sessions WHERE tenant_id='TENANT_ID' \
    GROUP BY minute ORDER BY minute DESC LIMIT 30;\""

# Check if rate limiter (Bucket4j) is triggering 429s
ssh root@$VPS_HOST "docker logs eudi-api-gateway --tail 200 | grep -i '429\|rate.limit\|bucket4j'"
```

**Mitigate**
```bash
# Revoke a compromised API key immediately via admin endpoint
curl -X DELETE https://$DOMAIN/admin/api-keys/KEY_ID \
  -H "X-Admin-Key: YOUR_ADMIN_KEY"

# Block an abusive IP at nginx level (add to nginx config and reload)
ssh root@$VPS_HOST "echo 'deny ABUSIVE_IP;' >> /etc/nginx/conf.d/blocklist.conf && docker exec eudi-nginx nginx -s reload"
```

**Post-incident**
- Rotate `JWT_SIGNING_KEY` and `ADMIN_KEY_HASH` — see [runbook-rotation.md §1 and §5](runbook-rotation.md)
- Review full access log for the incident window
- File incident report with CNIL if personal data may have been exposed (RGPD Art. 33, 72h deadline)

**Communication template**
```
Subject: [EUDI Verifier] Security investigation in progress

We have detected unusual authentication patterns on our platform and are investigating.
As a precaution, we recommend rotating any API keys that may have been exposed.
We will provide a full incident report within 24 hours. No credential data is stored in plaintext.
```

---

## 7. Data Loss Requiring Restore from Backup

**Detection:** Accidental table drop; Flyway migration destructive error; storage volume corruption.

**Diagnose**
```bash
# Verify postgres container is up and database is accessible
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c '\dt'"

# Check table row counts (0 rows on a live table = likely data loss)
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT relname, n_live_tup FROM pg_stat_user_tables ORDER BY n_live_tup DESC;\""
```

**Mitigate** — full procedure in [runbook-backups.md](runbook-backups.md)

```bash
# 1. Stop api-gateway to prevent writes during restore
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml stop api-gateway"

# 2. List available backups
set -a; source /opt/eudi-wallet/.env; set +a
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" \
  s3 ls "s3://${BACKUP_S3_BUCKET}/postgres/" --human-readable --summarize

# 3. Run restore (replace BACKUP_FILENAME with the chosen backup)
/opt/eudi-wallet/infra/scripts/backup-pg.sh restore BACKUP_FILENAME

# 4. Restart api-gateway
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml start api-gateway"

# 5. Validate
curl -fsS https://$DOMAIN/actuator/health | jq
```

**Post-incident**
- Identify the root cause (migration script, accidental DROP, storage failure)
- Verify row counts match the backup timestamp expectations
- Notify affected tenants of the data window that was lost (RPO = 24h)

**Communication template**
```
Subject: [EUDI Verifier] Data recovery in progress — service temporarily suspended

We are performing an emergency database restore due to a data integrity issue.
The API is offline while the restore completes (estimated RTO: 30 minutes).
Verification data from the last 24 hours may be affected. We will confirm the exact window once restored.
```
