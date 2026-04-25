# EUDI Wallet Verifier — Secret Rotation Procedures

> Related: [runbook.md](runbook.md) · [runbook-incidents.md](runbook-incidents.md)
>
> All rotations follow this pattern: generate → update → verify → rollback-if-broken.
> All commands assume you are already SSH'd to the VPS unless stated otherwise.

---

## 1. JWT_SIGNING_KEY

> **Warning:** Rotating this key invalidates all active dashboard sessions. Schedule for a low-traffic window (e.g. Sunday 02:00–04:00 UTC).

**Trigger:** Every 90 days or immediately after a suspected key leak.

**Generate**
```bash
# ES256 JWK private key, base64-encoded JSON
docker run --rm alpine/openssl sh -c \
  "openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 | \
   openssl pkey -pubout 2>/dev/null" \
  | base64 -w 0
# For a proper JWK: use the existing key generation utility in api-gateway or
# generate via: https://mkjwk.org (EC, P-256, Key Use: Signature, Algorithm: ES256)
# Copy the private key JSON, then base64-encode it:
echo -n '{"kty":"EC","d":"...","crv":"P-256",...}' | base64 -w 0
```

**Update**
```bash
# 1. Update .env on VPS
sed -i "s|^JWT_SIGNING_KEY=.*|JWT_SIGNING_KEY=NEW_BASE64_JWK|" /opt/eudi-wallet/.env

# 2. Update GitHub Actions secret (from your local machine)
gh secret set JWT_SIGNING_KEY --body "NEW_BASE64_JWK" --repo your-org/eudi-wallet

# 3. Restart api-gateway
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

**Verify**
```bash
curl -fsS https://$DOMAIN/actuator/health | jq '.status'
# Expected: "UP"
# Confirm dashboard login generates a new valid session token
```

**Rollback**
```bash
sed -i "s|^JWT_SIGNING_KEY=.*|JWT_SIGNING_KEY=PREVIOUS_BASE64_JWK|" /opt/eudi-wallet/.env
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

---

## 2. STRIPE_SECRET_KEY

**Trigger:** Every 180 days; immediately if key appears in logs or is leaked.

**Generate**
1. Log in to https://dashboard.stripe.com → Developers → API keys
2. Click **Roll key** on the live secret key (`sk_live_...`)
3. Copy the new key immediately (shown once)

**Update**
```bash
sed -i "s|^STRIPE_SECRET_KEY=.*|STRIPE_SECRET_KEY=sk_live_NEW_KEY|" /opt/eudi-wallet/.env
gh secret set STRIPE_SECRET_KEY --body "sk_live_NEW_KEY" --repo your-org/eudi-wallet
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

**Verify**
```bash
# Trigger a test webhook event from Stripe dashboard → Developers → Webhooks → Send test event
# Confirm it appears as 200 in Stripe's delivery log
docker logs eudi-api-gateway --tail 20 | grep -i stripe
```

**Rollback**
- Stripe does not allow reverting a rolled key. If the new key fails, roll it again from the Stripe dashboard and repeat the update step.

---

## 3. STRIPE_WEBHOOK_SECRET

**Trigger:** Every 180 days; immediately if the endpoint URL changes or the secret is leaked.

**Generate**
1. Stripe dashboard → Developers → Webhooks → select your endpoint
2. Click **Reveal** under "Signing secret", then **Roll secret**
3. Copy the new `whsec_...` value

**Update**
```bash
sed -i "s|^STRIPE_WEBHOOK_SECRET=.*|STRIPE_WEBHOOK_SECRET=whsec_NEW_SECRET|" /opt/eudi-wallet/.env
gh secret set STRIPE_WEBHOOK_SECRET --body "whsec_NEW_SECRET" --repo your-org/eudi-wallet
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

**Verify**
```bash
# Send a test webhook from Stripe dashboard and confirm it succeeds (200 response)
docker logs eudi-api-gateway --tail 20 | grep -i 'webhook\|stripe'
```

**Rollback**
- Stripe webhook secrets cannot be reverted. Roll again from the Stripe dashboard if the new secret fails.

---

## 4. BREVO_API_KEY

**Trigger:** Every 180 days; immediately if leaked.

**Generate**
1. Log in to https://app.brevo.com → Settings → API Keys
2. Click **Generate a new API key**, copy the value

**Update**
```bash
sed -i "s|^BREVO_API_KEY=.*|BREVO_API_KEY=NEW_BREVO_KEY|" /opt/eudi-wallet/.env
gh secret set BREVO_API_KEY --body "NEW_BREVO_KEY" --repo your-org/eudi-wallet
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

**Verify**
```bash
# Trigger a test tenant registration to confirm welcome email sends
curl -X POST https://$DOMAIN/tenants/register \
  -H "Content-Type: application/json" \
  -d '{"companyName":"Rotation Test","email":"ops+test@eudi-verifier.eu","planName":"starter"}'
# Confirm email arrives; delete the test tenant via admin panel
docker logs eudi-api-gateway --tail 20 | grep -i brevo
```

**Rollback**
```bash
sed -i "s|^BREVO_API_KEY=.*|BREVO_API_KEY=PREVIOUS_KEY|" /opt/eudi-wallet/.env
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

---

## 5. ADMIN_KEY_HASH (and raw admin key)

**Trigger:** Every 90 days; immediately after any suspected admin panel compromise.

**Generate**
```bash
# Generate a new 32-byte random admin key and compute its SHA-256 hash
NEW_ADMIN_KEY=$(openssl rand -hex 16)
NEW_ADMIN_HASH=$(echo -n "$NEW_ADMIN_KEY" | sha256sum | cut -d' ' -f1)
echo "Admin key  : $NEW_ADMIN_KEY"
echo "Admin hash : $NEW_ADMIN_HASH"
# Save the raw key in your password manager — it is NOT stored anywhere else
```

**Update**
```bash
sed -i "s|^ADMIN_KEY_HASH=.*|ADMIN_KEY_HASH=$NEW_ADMIN_HASH|" /opt/eudi-wallet/.env
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
# No GitHub Actions secret needed — hash is deployed via .env only
```

**Verify**
```bash
curl -X GET https://$DOMAIN/admin/tenants \
  -H "X-Admin-Key: $NEW_ADMIN_KEY" | jq '.[] | .companyName' | head 5
# Expected: list of tenant names, HTTP 200
```

**Rollback**
```bash
sed -i "s|^ADMIN_KEY_HASH=.*|ADMIN_KEY_HASH=PREVIOUS_HASH|" /opt/eudi-wallet/.env
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

---

## 6. POSTGRES_PASSWORD

**Trigger:** Every 180 days; immediately if the password appears in logs or is leaked.

**Generate**
```bash
NEW_PG_PASS=$(openssl rand -base64 24 | tr -d '/+=')
echo "New password: $NEW_PG_PASS"
```

**Update**
```bash
# 1. Change password in PostgreSQL first (while it is still running with the old password)
docker exec eudi-postgres psql -U $POSTGRES_USER -d $POSTGRES_DB \
  -c "ALTER USER $POSTGRES_USER PASSWORD '$NEW_PG_PASS';"

# 2. Update .env
sed -i "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=$NEW_PG_PASS|" /opt/eudi-wallet/.env
# Also update SPRING_DATASOURCE_PASSWORD if separately set
sed -i "s|^SPRING_DATASOURCE_PASSWORD=.*|SPRING_DATASOURCE_PASSWORD=$NEW_PG_PASS|" /opt/eudi-wallet/.env

# 3. Restart api-gateway so it picks up the new credentials
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
# Restart postgres only if required (password change takes effect without restart)
```

**Verify**
```bash
curl -fsS https://$DOMAIN/actuator/health | jq '.components.db.status'
# Expected: "UP"
```

**Rollback**
```bash
# Revert PostgreSQL password first, then .env, then restart api-gateway
docker exec eudi-postgres psql -U $POSTGRES_USER -d $POSTGRES_DB \
  -c "ALTER USER $POSTGRES_USER PASSWORD 'PREVIOUS_PASS';"
sed -i "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=PREVIOUS_PASS|" /opt/eudi-wallet/.env
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

---

## 7. REDIS_PASSWORD

> **Note:** Changing the Redis password requires restarting both `eudi-redis` and `eudi-api-gateway` (api-gateway holds the Redis connection pool).

**Trigger:** Every 180 days; immediately if leaked.

**Generate**
```bash
NEW_REDIS_PASS=$(openssl rand -base64 24 | tr -d '/+=')
echo "New password: $NEW_REDIS_PASS"
```

**Update**
```bash
sed -i "s|^REDIS_PASSWORD=.*|REDIS_PASSWORD=$NEW_REDIS_PASS|" /opt/eudi-wallet/.env

cd /opt/eudi-wallet
# Restart Redis with the new password (brief cache miss — acceptable)
docker compose -f infra/docker/docker-compose.prod.yml stop redis
docker compose -f infra/docker/docker-compose.prod.yml up -d redis

# Wait for Redis to be healthy, then restart api-gateway
sleep 10
docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

**Verify**
```bash
docker exec eudi-redis redis-cli -a $NEW_REDIS_PASS ping
# Expected: PONG
curl -fsS https://$DOMAIN/actuator/health | jq '.status'
# Expected: "UP"
```

**Rollback**
```bash
sed -i "s|^REDIS_PASSWORD=.*|REDIS_PASSWORD=PREVIOUS_PASS|" /opt/eudi-wallet/.env
cd /opt/eudi-wallet
docker compose -f infra/docker/docker-compose.prod.yml stop redis
docker compose -f infra/docker/docker-compose.prod.yml up -d redis
sleep 10
docker compose -f infra/docker/docker-compose.prod.yml restart api-gateway
```

---

## 8. GRAFANA_PASSWORD

**Trigger:** Every 180 days; immediately if leaked.

**Generate**
```bash
NEW_GRAFANA_PASS=$(openssl rand -base64 16 | tr -d '/+=')
echo "New password: $NEW_GRAFANA_PASS"
```

**Update**
```bash
sed -i "s|^GRAFANA_PASSWORD=.*|GRAFANA_PASSWORD=$NEW_GRAFANA_PASS|" /opt/eudi-wallet/.env

# Also reset via Grafana API (takes effect without container restart)
curl -X PUT https://$DOMAIN/grafana/api/user/password \
  -H "Content-Type: application/json" \
  -u "admin:CURRENT_PASSWORD" \
  -d "{\"oldPassword\":\"CURRENT_PASSWORD\",\"newPassword\":\"$NEW_GRAFANA_PASS\",\"confirmNew\":\"$NEW_GRAFANA_PASS\"}"

# Restart Grafana to also pick up the .env change for next startup
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart grafana
```

**Verify**
```bash
curl -fsS -u "admin:$NEW_GRAFANA_PASS" https://$DOMAIN/grafana/api/org | jq '.name'
# Expected: your org name
```

**Rollback**
```bash
sed -i "s|^GRAFANA_PASSWORD=.*|GRAFANA_PASSWORD=PREVIOUS_PASS|" /opt/eudi-wallet/.env
cd /opt/eudi-wallet && docker compose -f infra/docker/docker-compose.prod.yml restart grafana
```

---

## 9. AWS Backup Keys (AWS_ACCESS_KEY_ID / AWS_SECRET_ACCESS_KEY)

**Trigger:** Every 90 days; immediately if leaked. These keys have write access to the backup bucket.

**Generate**
1. Log in to AWS Console → IAM → Users → `eudi-backup-user` → Security credentials
2. Click **Create access key**, copy both values
3. Do NOT delete the old key yet

**Update**
```bash
sed -i "s|^AWS_ACCESS_KEY_ID=.*|AWS_ACCESS_KEY_ID=NEW_ACCESS_KEY_ID|" /opt/eudi-wallet/.env
sed -i "s|^AWS_SECRET_ACCESS_KEY=.*|AWS_SECRET_ACCESS_KEY=NEW_SECRET_KEY|" /opt/eudi-wallet/.env

gh secret set AWS_ACCESS_KEY_ID --body "NEW_ACCESS_KEY_ID" --repo your-org/eudi-wallet
gh secret set AWS_SECRET_ACCESS_KEY --body "NEW_SECRET_KEY" --repo your-org/eudi-wallet
```

**Verify**
```bash
# Test backup connectivity with new credentials
set -a; source /opt/eudi-wallet/.env; set +a
aws --endpoint-url "${BACKUP_S3_ENDPOINT}" \
  s3 ls "s3://${BACKUP_S3_BUCKET}/postgres/" --human-readable | tail -5
# Expected: list of backup files

# Run a manual backup to confirm write access
/opt/eudi-wallet/infra/scripts/backup-pg.sh
```

**Rollback**
```bash
# Restore old key values in .env and GitHub secrets, then re-verify
# Only delete the new IAM key once the old one is confirmed working
```

> After verifying the new keys work, delete the old IAM key from the AWS Console.
