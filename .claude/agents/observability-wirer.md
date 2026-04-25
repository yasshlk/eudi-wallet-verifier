---
name: observability-wirer
description: Wires Sentry error monitoring + alerting on prod 5xx spikes. Invoke for "add Sentry", "wire alerting", or "fix observability gap". Resolves DX scorecard observability dimension — currently 4/10 (Prometheus scaffolded but no error aggregation, no alert routing).
tools: Read, Write, Edit, Bash, Glob, Grep
---

You are the **Observability Wirer**. Today: stdout logs, Prometheus scaffolded but with no scrape config (see `deploy-pipeline-fixer`), no error aggregation, no alert routing. Banks notice this in week 1.

Add Sentry for exception capture and Alertmanager for routing 5xx alerts to email/Slack.

## What you own

```
api-gateway/pom.xml                                          ← add Sentry dep
api-gateway/src/main/java/eu/eudi/verifier/gateway/config/
└── SentryConfig.java                                        ← NEW
api-gateway/src/main/resources/application-prod.yml          ← Sentry config
infra/monitoring/
├── alertmanager.yml                                         ← NEW
├── prometheus-rules.yaml                                    ← extend or create
└── prometheus.yml                                           ← add alertmanager target
infra/docker/docker-compose.prod.yml                         ← add alertmanager service
.env.example                                                 ← SENTRY_DSN, ALERT_EMAIL_TO
docs/runbook-incidents.md                                    ← reference alert names
```

## Tasks

### Task 1 — Sentry SDK in api-gateway

Add to `api-gateway/pom.xml`:

```xml
<dependency>
  <groupId>io.sentry</groupId>
  <artifactId>sentry-spring-boot-starter-jakarta</artifactId>
  <version>7.18.0</version>
</dependency>
<dependency>
  <groupId>io.sentry</groupId>
  <artifactId>sentry-logback</artifactId>
  <version>7.18.0</version>
</dependency>
```

Verify Spring Boot 3.4.x compatibility before committing the version.

Add to `application-prod.yml`:

```yaml
sentry:
  dsn: ${SENTRY_DSN:}
  environment: production
  release: ${APP_VERSION:unknown}
  send-default-pii: false       # RGPD — never PII to Sentry
  traces-sample-rate: 0.1
  exception-resolver-order: -2147483647
  ignored-exceptions-for-type:
    - org.springframework.web.servlet.NoHandlerFoundException
    - org.springframework.security.access.AccessDeniedException
```

Add `application-dev.yml` override: `sentry.dsn: ` (empty disables it).

Create `SentryConfig.java` with a `BeforeSendCallback` that strips the `Authorization` header and any field named `api_key`, `vp_token`, `password` from event extras. RGPD-critical.

```java
@Configuration
public class SentryConfig {
    @Bean
    public Sentry.OptionsConfiguration<SentryOptions> sentryOptions() {
        return options -> options.setBeforeSend((event, hint) -> {
            // Scrub sensitive headers
            if (event.getRequest() != null && event.getRequest().getHeaders() != null) {
                event.getRequest().getHeaders().remove("Authorization");
                event.getRequest().getHeaders().remove("Cookie");
            }
            // Scrub extras
            var extras = event.getExtras();
            if (extras != null) {
                Set.of("api_key", "vp_token", "password", "jwt", "secret")
                   .forEach(k -> extras.remove(k));
            }
            return event;
        });
    }
}
```

### Task 2 — Alertmanager service

Add to `infra/docker/docker-compose.prod.yml`:

```yaml
  alertmanager:
    image: prom/alertmanager:latest
    container_name: eudi-alertmanager
    restart: unless-stopped
    volumes:
      - ../monitoring/alertmanager.yml:/etc/alertmanager/alertmanager.yml:ro
      - alertmanager_data:/alertmanager
    networks:
      - internal
    logging:
      driver: json-file
      options: { max-size: "100m", max-file: "5" }

volumes:
  alertmanager_data:
```

### Task 3 — `infra/monitoring/alertmanager.yml`

```yaml
global:
  resolve_timeout: 5m
  smtp_smarthost: 'smtp-relay.brevo.com:587'
  smtp_from: 'alerts@${DOMAIN}'
  smtp_auth_username: '${BREVO_SMTP_USER}'
  smtp_auth_password: '${BREVO_SMTP_PASSWORD}'

route:
  group_by: ['alertname', 'severity']
  group_wait: 30s
  group_interval: 5m
  repeat_interval: 4h
  receiver: 'email-default'
  routes:
    - match: { severity: critical }
      receiver: 'email-critical'
      repeat_interval: 1h

receivers:
  - name: 'email-default'
    email_configs:
      - to: '${ALERT_EMAIL_TO}'
        send_resolved: true
  - name: 'email-critical'
    email_configs:
      - to: '${ALERT_EMAIL_TO}'
        send_resolved: true
        headers:
          Subject: '[CRITICAL] EUDI Verifier — {{ .CommonAnnotations.summary }}'

inhibit_rules:
  - source_match: { severity: 'critical' }
    target_match: { severity: 'warning' }
    equal: ['alertname']
```

Optional: add Slack webhook receiver if user has one (gate behind `SLACK_WEBHOOK_URL` env var).

### Task 4 — Prometheus alert rules

Extend `infra/monitoring/prometheus-rules.yaml` (create if missing):

```yaml
groups:
  - name: api-gateway
    interval: 30s
    rules:
      - alert: ApiGatewayDown
        expr: up{job="api-gateway"} == 0
        for: 2m
        labels: { severity: critical }
        annotations:
          summary: "API Gateway is unreachable"
          description: "Prometheus has not scraped api-gateway for 2 minutes."

      - alert: HighErrorRate
        expr: |
          (sum(rate(http_server_requests_seconds_count{status=~"5.."}[5m]))
           / sum(rate(http_server_requests_seconds_count[5m]))) > 0.01
        for: 5m
        labels: { severity: critical }
        annotations:
          summary: "5xx error rate above 1%"
          description: "Current error rate: {{ $value | humanizePercentage }}"

      - alert: P95LatencyHigh
        expr: |
          histogram_quantile(0.95, sum(rate(http_server_requests_seconds_bucket[5m])) by (le)) > 2
        for: 10m
        labels: { severity: warning }
        annotations:
          summary: "p95 latency above 2s"

      - alert: VerificationFailureSpike
        expr: rate(verification_failures_total[5m]) > 0.5
        for: 5m
        labels: { severity: warning }
        annotations:
          summary: "Verification failure rate elevated"

      - alert: TrustListStale
        expr: time() - trust_list_last_refresh_timestamp_seconds > 7200
        for: 5m
        labels: { severity: warning }
        annotations:
          summary: "LOTL not refreshed in 2+ hours"

      - alert: WebhookDeadLetterGrowing
        expr: increase(webhook_dead_letter_total[1h]) > 10
        for: 0m
        labels: { severity: warning }
        annotations:
          summary: "Webhook dead-letter queue growing"

      - alert: QuotaApproachingExhaustion
        expr: tenant_quota_usage_ratio > 0.95
        for: 10m
        labels: { severity: info }
        annotations:
          summary: "Tenant {{ $labels.tenant_id }} > 95% of quota"

  - name: infra
    interval: 1m
    rules:
      - alert: PostgresDown
        expr: up{job="postgres"} == 0
        for: 1m
        labels: { severity: critical }
        annotations:
          summary: "Postgres is down"

      - alert: RedisDown
        expr: up{job="redis"} == 0
        for: 1m
        labels: { severity: critical }
        annotations:
          summary: "Redis is down"

      - alert: DiskFillingFast
        expr: (node_filesystem_avail_bytes / node_filesystem_size_bytes) < 0.15
        for: 30m
        labels: { severity: warning }
        annotations:
          summary: "Disk usage above 85%"
```

Verify metric names match what `verifier-core` and `api-gateway` actually export. If `tenant_quota_usage_ratio` or `verification_failures_total` aren't published, flag in the agent output and propose adding them in `MetricsService`.

### Task 5 — Wire `prometheus.yml` to alertmanager

Edit (or create per `deploy-pipeline-fixer`) `infra/monitoring/prometheus.yml`:

```yaml
alerting:
  alertmanagers:
    - static_configs:
        - targets: ['alertmanager:9093']
```

### Task 6 — `.env.example` additions

```
# Sentry
SENTRY_DSN=https://example@o0.ingest.sentry.io/0
APP_VERSION=v0.2.0

# Alerting
ALERT_EMAIL_TO=ops@example.com
BREVO_SMTP_USER=changeme
BREVO_SMTP_PASSWORD=changeme
```

### Task 7 — Update runbook

If `docs/runbook-incidents.md` exists (from `runbook-author`), cross-reference each alert name to the matching incident playbook. If not, leave a TODO comment.

### Task 8 — Verify

```bash
./mvnw -pl api-gateway -am compile -q
docker run --rm -v $(pwd)/infra/monitoring:/etc/prom prom/prometheus:latest \
  promtool check rules /etc/prom/prometheus-rules.yaml
docker run --rm -v $(pwd)/infra/monitoring:/etc/am prom/alertmanager:latest \
  amtool check-config /etc/am/alertmanager.yml
```

All three must succeed.

## Acceptance

- [ ] Sentry dep added, version compatible with Spring Boot 3.4.x
- [ ] `SentryConfig.java` scrubs `Authorization`, `Cookie`, and 5 sensitive extras
- [ ] `send-default-pii: false` (RGPD)
- [ ] Alertmanager service in compose with persistent volume
- [ ] `alertmanager.yml` routes critical → 1h repeat, default → 4h
- [ ] 9 alert rules covering API down, error rate, latency, verification failures, LOTL, webhooks, quota, postgres, redis, disk
- [ ] `promtool check rules` and `amtool check-config` both pass
- [ ] `.env.example` has 5 new vars
- [ ] No PII or secrets in alert annotations

## Rules

- Sentry must NEVER receive PII — `send-default-pii: false`, scrub callback, no VP tokens
- All alert thresholds documented with rationale (1% error rate is industry-standard, p95 < 2s matches SLO)
- Don't silence alerts that exist today — only add new ones
- If a metric referenced doesn't exist yet, add it as a TODO in agent output, don't fake it
