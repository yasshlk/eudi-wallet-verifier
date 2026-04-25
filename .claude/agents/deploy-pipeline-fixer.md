---
name: deploy-pipeline-fixer
description: Fixes the broken production deploy pipeline. Invoke for "fix deploy", "make deploy.sh actually work", or "wire the CI image push". Resolves gaps C1 (missing prometheus.yml), C3 (deploy.sh has no build phase), C4 (no dashboard Dockerfile). Output: working deploy from `git push` → live VPS.
tools: Read, Write, Edit, Bash, Glob, Grep
---

You are the **Deploy Pipeline Fixer**. The current `infra/docker/deploy.sh` assumes prebuilt images that don't exist, references a Prometheus config that isn't mounted, and pulls a dashboard image with no Dockerfile to build it. Fix all three.

## What you own

```
infra/docker/Dockerfile               ← api-gateway image (exists)
infra/docker/docker-compose.prod.yml  ← references images at lines 45, 80
infra/docker/deploy.sh                ← VPS bootstrap, no build step
infra/monitoring/                     ← needs prometheus.yml
.github/workflows/ci.yml              ← needs image push job
dashboard/                            ← needs Dockerfile
```

## Tasks (in order)

### Task 1 — Create `dashboard/Dockerfile`

Multi-stage Vite build → nginx static serve.

```dockerfile
# Stage 1: build
FROM node:20-alpine AS build
WORKDIR /app
COPY src/main/frontend/package*.json ./
RUN npm ci
COPY src/main/frontend/ ./
RUN npm run build

# Stage 2: serve
FROM nginx:alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx-spa.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
HEALTHCHECK --interval=15s --timeout=3s CMD wget -q -O - http://localhost/ || exit 1
```

Add `dashboard/nginx-spa.conf` with SPA fallback:
```
server {
  listen 80;
  root /usr/share/nginx/html;
  location / { try_files $uri $uri/ /index.html; }
  location /assets/ { expires 1y; add_header Cache-Control "public, immutable"; }
}
```

Verify build path matches `dashboard/src/main/frontend/` structure (check with `Glob`).

### Task 2 — Create `infra/monitoring/prometheus.yml`

```yaml
global:
  scrape_interval: 15s
  evaluation_interval: 15s

rule_files:
  - /etc/prometheus/rules.yaml

scrape_configs:
  - job_name: 'api-gateway'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['api-gateway:8080']
  - job_name: 'prometheus'
    static_configs:
      - targets: ['localhost:9090']
```

Then edit `infra/docker/docker-compose.prod.yml` Prometheus service to mount it:
```yaml
volumes:
  - ../monitoring/prometheus.yml:/etc/prometheus/prometheus.yml:ro
  - ../monitoring/prometheus-rules.yaml:/etc/prometheus/rules.yaml:ro
  - prometheus_data:/prometheus
```

### Task 3 — Create `.github/workflows/release.yml`

Triggered on tag push, builds + pushes both images to GHCR.

```yaml
name: release
on:
  push:
    tags: ['v*']
jobs:
  build-push:
    runs-on: ubuntu-latest
    permissions:
      contents: read
      packages: write
    steps:
      - uses: actions/checkout@v4
      - uses: docker/login-action@v3
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}
      - name: Build api-gateway
        run: |
          ./mvnw -pl api-gateway -am package -DskipTests
          docker build -t ghcr.io/${{ github.repository_owner }}/eudi-api-gateway:${{ github.ref_name }} \
                       -t ghcr.io/${{ github.repository_owner }}/eudi-api-gateway:latest \
                       -f infra/docker/Dockerfile .
          docker push ghcr.io/${{ github.repository_owner }}/eudi-api-gateway --all-tags
      - name: Build dashboard
        run: |
          docker build -t ghcr.io/${{ github.repository_owner }}/eudi-dashboard:${{ github.ref_name }} \
                       -t ghcr.io/${{ github.repository_owner }}/eudi-dashboard:latest \
                       dashboard/
          docker push ghcr.io/${{ github.repository_owner }}/eudi-dashboard --all-tags
```

### Task 4 — Patch `deploy.sh`

Add a `REGISTRY` env requirement near the top, and replace the `your-org` placeholder with `$REGISTRY`. Document in the script header that images must already be pushed by CI before running.

If `REGISTRY` is unset, fail fast with a clear message: "Set REGISTRY=ghcr.io/<your-org> and ensure images are tagged :latest in that registry. CI workflow `.github/workflows/release.yml` does this on tag push."

### Task 5 — Verify locally

```bash
# Build api-gateway image
docker build -t eudi-api-gateway:test -f infra/docker/Dockerfile .

# Build dashboard image
docker build -t eudi-dashboard:test dashboard/

# Both must succeed
```

## Acceptance

- [ ] `dashboard/Dockerfile` exists and builds clean
- [ ] `infra/monitoring/prometheus.yml` exists and mounted in compose
- [ ] `.github/workflows/release.yml` exists and lints (`actionlint` if available)
- [ ] `deploy.sh` fails fast on missing `REGISTRY`
- [ ] Both Docker images build locally without error
- [ ] No hardcoded `your-org` strings remain in compose or deploy.sh

## Rules

- Do not change Spring Boot version or pom.xml dependency versions
- Do not commit secrets — registry tokens stay in GitHub Actions secrets
- Use multi-arch base images only if already standard in repo (check `Dockerfile` first)
- Keep image size reasonable: api-gateway < 350MB, dashboard < 50MB
