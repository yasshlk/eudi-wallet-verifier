# EUDI Wallet Verifier — Production Runbook

> Last updated: 2026-04-25 | Release: v0.1.0-mvp
> Related: [runbook-incidents.md](runbook-incidents.md) · [runbook-rotation.md](runbook-rotation.md) · [runbook-backups.md](runbook-backups.md)

---

## 1. Service Map

| Service      | Container          | Internal port | Healthcheck endpoint                      | Owner agent       |
|--------------|--------------------|---------------|-------------------------------------------|-------------------|
| PostgreSQL   | eudi-postgres      | 5432          | `pg_isready -U $POSTGRES_USER`            | api-gateway-dev   |
| Redis        | eudi-redis         | 6379          | `redis-cli -a $REDIS_PASSWORD ping`       | api-gateway-dev   |
| API Gateway  | eudi-api-gateway   | 8080          | `http://localhost:8080/actuator/health`   | api-gateway-dev   |
| Dashboard    | eudi-dashboard     | 80            | `http://localhost:80`                     | dashboard-dev     |
| Nginx        | eudi-nginx         | 80, 443       | n/a (proxy only)                          | devops            |
| Prometheus   | eudi-prometheus    | 9090          | n/a                                       | monitoring        |
| Grafana      | eudi-grafana       | 3000 (internal)| n/a                                      | monitoring        |

All containers share the `internal` bridge network. Only `eudi-nginx` exposes ports 80/443 to the host.

---

## 2. Quick Triage

```bash
# Full stack status
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml ps"

# API health (run from any machine with internet access)
curl -fsS https://$DOMAIN/actuator/health | jq

# Tail API logs (last 100 lines, follow)
ssh root@$VPS_HOST "docker logs eudi-api-gateway --tail 100 -f"

# Tail all service logs
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml logs --tail 50 -f"

# Recent verifications count (last hour)
ssh root@$VPS_HOST "docker exec eudi-postgres psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \
  \"SELECT count(*) FROM verification_sessions WHERE created_at > now() - interval '1 hour';\""

# Check nginx error log
ssh root@$VPS_HOST "docker logs eudi-nginx --tail 50"

# Check JVM heap usage (requires Actuator metrics)
curl -fsS https://$DOMAIN/actuator/metrics/jvm.memory.used | jq '.measurements[0].value'

# Redis connectivity check
ssh root@$VPS_HOST "docker exec eudi-redis redis-cli -a \$REDIS_PASSWORD ping"
```

---

## 3. Common Issues

| Symptom | First check | Likely cause | Fix command |
|---------|-------------|--------------|-------------|
| 502 from nginx | `docker logs eudi-nginx --tail 20` | api-gateway or dashboard container down | `ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway"` |
| 5xx spike on `/v1/` | `docker logs eudi-api-gateway --tail 100` | DB connection pool exhausted or bug | Check `eudi-postgres` health; restart api-gateway if pool is the cause |
| 401 on all requests | `curl -fsS https://$DOMAIN/actuator/health` | JWT_SIGNING_KEY missing or rotated | Verify `.env` has `JWT_SIGNING_KEY` set; restart api-gateway after fix |
| Webhooks not firing | `SELECT * FROM webhook_deliveries WHERE status='FAILED' ORDER BY created_at DESC LIMIT 10;` (run via psql) | Tenant webhook URL unreachable or SSRF-blocked | Check webhook URL is public and not RFC-1918; re-trigger via dashboard |
| Quota emails not sent | `docker logs eudi-api-gateway \| grep -i brevo` | `BREVO_API_KEY` invalid or missing | Verify key via Brevo dashboard; update `.env` and restart api-gateway |
| Stripe webhooks rejected | `docker logs eudi-api-gateway \| grep -i stripe` | `STRIPE_WEBHOOK_SECRET` mismatch | Re-copy signing secret from Stripe dashboard → update `.env` → restart |
| LOTL stale / TrustListStale alert | `curl -fsS https://$DOMAIN/actuator/health \| jq '.components.trustList'` | EC LOTL endpoint unreachable | Check https://ec.europa.eu/tools/lotl/eu-lotl.xml; fallback entries for FR/DE/IT are active |
| TLS expired / cert warning | `echo \| openssl s_client -connect $DOMAIN:443 2>/dev/null \| openssl x509 -noout -dates` | Certbot renewal cron failed | `ssh root@$VPS_HOST "certbot renew --force-renewal && docker exec eudi-nginx nginx -s reload"` |
| Disk full | `ssh root@$VPS_HOST "df -h /var/lib/docker"` | Log files or postgres volume grown | Prune old Docker logs: `docker system prune -f`; trim old backups from S3 |

---

## 4. SLO and Alert Thresholds

Source: `infra/monitoring/prometheus-rules.yaml`

| Alert name | Metric | Threshold | For | Severity | On-call action |
|------------|--------|-----------|-----|----------|----------------|
| HighErrorRateWarning | `http_server_requests_seconds_count{status=~"5.."}` / total | > 1% | 5 min | warning | Check api-gateway logs; see [incident-1](runbook-incidents.md#1-api-down) |
| HighErrorRateCritical | same | > 5% | 5 min | critical | Immediate rollback or restart; page secondary on-call |
| HighP95Latency | `histogram_quantile(0.95, http_server_requests_seconds_bucket)` | > 2s | 5 min | warning | Check DB query time; check JVM heap |
| TrustListStale | `eudi_trust_list_age_seconds` | > 86400s (24h) | immediate | critical | See [incident-5](runbook-incidents.md#5-lotl-feed-unreachable) |
| QuotaExceededSpike | `eudi_quota_exceeded_total` per tenant | > 10 events/min | 2 min | warning | Investigate tenant; check billing dispute flow |
| WebhookDeliveryFailureHigh | `eudi_webhook_delivery_total{status="failed"}` / total | > 20% | 10 min | warning | See [incident-4](runbook-incidents.md#4-webhook-dead-letter-queue-growing) |
| HighJvmHeapUsage | `jvm_memory_used_bytes{area="heap"}` / max | > 80% | 5 min | warning | Check for memory leak; scale JVM `-Xmx` in `.env` `JAVA_OPTS` |
| HighVerificationRate | `eudi_verifications_total` | > 1000/min | 5 min | info | Capacity planning signal; no immediate action needed |

---

## 5. Rollback Procedure

```bash
# 1. List available image tags
ssh root@$VPS_HOST "docker images ghcr.io/\$REGISTRY_ORG/eudi-api-gateway"
# Example output:
# ghcr.io/your-org/eudi-api-gateway   v0.1.0-mvp   sha256:abc123   2 days ago   ...

# 2. Stop the api-gateway
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml stop api-gateway"

# 3. Edit VERSION in .env to the previous known-good tag
ssh root@$VPS_HOST "sed -i 's/^VERSION=.*/VERSION=v0.1.0-mvp/' /opt/eudi-wallet/.env"

# 4. Start with the previous image
ssh root@$VPS_HOST "cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml up -d api-gateway"

# 5. Verify health within 90 seconds
for i in {1..18}; do
  curl -fsS https://$DOMAIN/actuator/health && echo " — UP" && break
  echo "Attempt $i/18 — waiting..."
  sleep 5
done
```

Same procedure applies to `eudi-dashboard` — replace `api-gateway` with `dashboard` in the commands above.

---

## 6. Database Recovery

Full restore procedure: see **[docs/runbook-backups.md](runbook-backups.md)**.

```bash
# List available backups
set -a; source /opt/eudi-wallet/.env; set +a
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" \
  s3 ls "s3://${BACKUP_S3_BUCKET}/postgres/" \
  --human-readable --summarize

# Restore script
/opt/eudi-wallet/infra/scripts/backup-pg.sh restore <backup-filename>
```

RPO = 24 hours (nightly at 03:00 UTC). RTO ≈ 30 minutes.

---

## 7. Contact and Escalation

```
Primary on-call:    <name>  <phone>  <email>
Secondary on-call:  <name>  <phone>  <email>
Escalation manager: <name>  <phone>
Stripe support:     support@stripe.com  |  https://dashboard.stripe.com
Brevo support:      contact@brevo.com   |  https://app.brevo.com
EC Trust List:      https://ec.europa.eu/digital-building-blocks/tracker
```
