#!/usr/bin/env bash
# deploy.sh — first-time VPS deployment script for EUDI Wallet Verifier
# Run as root (or sudo) on a fresh Ubuntu 22.04 / Debian 12 server.
#
# Usage:
#   export DOMAIN=api.eudi-verifier.eu
#   export EMAIL=you@example.com
#   curl -fsSL https://raw.githubusercontent.com/your-org/eudi-wallet/main/infra/docker/deploy.sh | bash
set -euo pipefail

DOMAIN="${DOMAIN:?Set DOMAIN env var, e.g. api.eudi-verifier.eu}"
EMAIL="${EMAIL:?Set EMAIL env var for Let's Encrypt}"
REPO="${REPO:-https://github.com/your-org/eudi-wallet.git}"
APP_DIR="/opt/eudi-wallet"

REGISTRY="${REGISTRY:-}"
if [ -z "$REGISTRY" ]; then
  echo "ERROR: REGISTRY must be set (e.g. ghcr.io/your-org). Images must be pushed by CI before running this script."
  echo "See .github/workflows/release.yml for the CI workflow that builds and pushes images on tag push."
  exit 1
fi

echo "========================================"
echo " EUDI Wallet Verifier — VPS Deployment"
echo " Domain : $DOMAIN"
echo " Email  : $EMAIL"
echo "========================================"

# ── 1. System packages ────────────────────────────────────────────────────────
apt-get update -qq
apt-get install -y -qq \
  curl git docker.io docker-compose-plugin \
  certbot python3-certbot-nginx nginx

systemctl enable --now docker

# ── 2. Clone repo ─────────────────────────────────────────────────────────────
if [ -d "$APP_DIR" ]; then
  echo "[2] Pulling latest code..."
  git -C "$APP_DIR" pull --ff-only
else
  echo "[2] Cloning repo..."
  git clone "$REPO" "$APP_DIR"
fi

# ── 3. Environment file ────────────────────────────────────────────────────────
if [ ! -f "$APP_DIR/.env" ]; then
  echo "[3] Creating .env from .env.example — EDIT THIS BEFORE CONTINUING"
  cp "$APP_DIR/.env.example" "$APP_DIR/.env"

  # Inject domain
  sed -i "s|DOMAIN=.*|DOMAIN=$DOMAIN|" "$APP_DIR/.env" 2>/dev/null || \
    echo "DOMAIN=$DOMAIN" >> "$APP_DIR/.env"

  # Generate a random admin key hash
  ADMIN_KEY=$(openssl rand -hex 16)
  ADMIN_HASH=$(echo -n "$ADMIN_KEY" | sha256sum | cut -d' ' -f1)
  echo ""
  echo "  ┌───────────────────────────────────────────────────────┐"
  echo "  │ SAVE THIS — shown only once:                          │"
  echo "  │ Admin key   : $ADMIN_KEY                │"
  echo "  │ Admin hash  : $ADMIN_HASH  │"
  echo "  └───────────────────────────────────────────────────────┘"
  sed -i "s|ADMIN_KEY_HASH=.*|ADMIN_KEY_HASH=$ADMIN_HASH|" "$APP_DIR/.env"

  echo ""
  echo "  ⚠  Edit $APP_DIR/.env and fill in:"
  echo "     POSTGRES_PASSWORD, JWT_SIGNING_KEY, STRIPE_SECRET_KEY,"
  echo "     STRIPE_WEBHOOK_SECRET, BREVO_API_KEY, REDIS_PASSWORD"
  echo ""
  read -r -p "  Press ENTER when .env is ready..."
fi

# ── 4. TLS certificate ────────────────────────────────────────────────────────
echo "[4] Obtaining Let's Encrypt certificate for $DOMAIN..."
certbot certonly --standalone \
  --non-interactive --agree-tos \
  --email "$EMAIL" \
  -d "$DOMAIN" \
  --pre-hook "systemctl stop nginx || true" \
  --post-hook "systemctl start nginx || true" || true

# ── 5. Fix nginx config domain placeholder ────────────────────────────────────
echo "[5] Configuring nginx..."
cp "$APP_DIR/infra/nginx/nginx.conf" /etc/nginx/conf.d/eudi.conf
sed -i "s|\${DOMAIN}|$DOMAIN|g" /etc/nginx/conf.d/eudi.conf
nginx -t && systemctl reload nginx

# ── 6. Pull prebuilt images and start containers ──────────────────────────────
echo "[6] Pulling Docker images from registry ($REGISTRY)..."
cd "$APP_DIR"
REGISTRY="$REGISTRY" docker compose -f infra/docker/docker-compose.prod.yml pull api-gateway dashboard

echo "[6] Starting services..."
REGISTRY="$REGISTRY" docker compose -f infra/docker/docker-compose.prod.yml up -d

# ── 7. Wait for health ────────────────────────────────────────────────────────
echo "[7] Waiting for API health check..."
for i in $(seq 1 24); do
  STATUS=$(curl -sf "http://localhost:8080/actuator/health" \
    | grep -o '"status":"[^"]*"' | head -1 | cut -d'"' -f4 || echo "DOWN")
  if [ "$STATUS" = "UP" ]; then
    echo "    ✓ API is UP"
    break
  fi
  echo "    Attempt $i/24 — status: $STATUS"
  sleep 5
done

# ── 8. Seed demo tenant ───────────────────────────────────────────────────────
echo "[8] Seeding demo tenant..."
SEED_RESPONSE=$(curl -sf -X POST "http://localhost:8080/admin/tenants" \
  -H "Content-Type: application/json" \
  -H "X-Admin-Key: $(grep ADMIN_KEY_HASH "$APP_DIR/.env" | cut -d= -f2)" \
  -d '{"companyName":"Demo Client","email":"demo@eudi-verifier.eu","planName":"starter","monthlyQuota":1000}' \
  || echo '{}')

RAW_KEY=$(echo "$SEED_RESPONSE" | grep -o '"rawApiKey":"[^"]*"' | cut -d'"' -f4 || true)
if [ -n "$RAW_KEY" ]; then
  echo ""
  echo "  ┌───────────────────────────────────────────────────────┐"
  echo "  │ DEMO TENANT API KEY (save this):                      │"
  echo "  │ $RAW_KEY │"
  echo "  └───────────────────────────────────────────────────────┘"
fi

# ── 9. Auto-renew cron ────────────────────────────────────────────────────────
echo "[9] Setting up Let's Encrypt auto-renewal..."
(crontab -l 2>/dev/null; echo "0 3 * * * certbot renew --quiet --post-hook 'docker exec eudi-nginx nginx -s reload'") | sort -u | crontab -

# ── 10. Nightly database backup cron ──────────────────────────────────────────
echo "[10] Setting up nightly Postgres backup (03:00 UTC)..."
(crontab -l 2>/dev/null; echo "0 3 * * * /opt/eudi-wallet/infra/scripts/backup-pg.sh >> /var/log/eudi-backup.log 2>&1") | sort -u | crontab -

echo ""
echo "========================================"
echo " Deployment complete!"
echo " Dashboard : https://$DOMAIN"
echo " API docs  : https://$DOMAIN/docs/developer-guide.html"
echo " Health    : https://$DOMAIN/health"
echo " Grafana   : https://$DOMAIN/grafana (port 3000 internal)"
echo "========================================"
