/*
 * Copyright (c) 2024 EUDI Wallet Verifier SaaS — Proprietary and Confidential.
 * All rights reserved. Unauthorised use, reproduction or distribution is prohibited.
 */
package eu.eudi.verifier.gateway.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import eu.eudi.verifier.core.cache.CaffeineTrustedIssuerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the EU LOTL trust-anchor revocation alert pipeline:
 * <ol>
 *   <li>{@link TrustListService} builds snapshots and publishes {@link TrustAnchorRevokedEvent}</li>
 *   <li>{@link TrustAlertNotificationService} fans-out emails with Redis deduplication</li>
 * </ol>
 *
 * <p>Pure JUnit 5 + Mockito — no Spring context loaded.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TrustAnchorRevocationAlertTest {

    // ── shared mocks ─────────────────────────────────────────────────────────

    @Mock private JdbcTemplate jdbc;
    @Mock private CaffeineTrustedIssuerRegistry registry;
    @Mock private MetricsService metricsService;
    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private BrevoEmailService brevoEmailService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private TrustListService trustListService;
    private TrustAlertNotificationService notificationService;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(valueOps);

        trustListService = new TrustListService(
            jdbc, registry, metricsService, redis, eventPublisher, objectMapper);

        notificationService = new TrustAlertNotificationService(
            jdbc, redis, brevoEmailService);
    }

    // =========================================================================
    // LOTL diff — event publishing
    // =========================================================================

    @Nested
    @DisplayName("TrustListService — LOTL diff detection")
    class LotlDiffTests {

        @Test
        @DisplayName("publishes event when a service transitions to 'revoked'")
        void publishesEvent_whenServiceBecomesRevoked() throws Exception {
            // Previous snapshot: service A is active
            Map<String, String> previous = Map.of(
                "CN=ServiceA", "http://uri.etsi.org/TrstSvr/Svcstatus/granted");
            when(valueOps.get(TrustListService.LOTL_SNAPSHOT_KEY))
                .thenReturn(objectMapper.writeValueAsString(previous));

            // New LOTL document: service A is now revoked
            String xml = buildLotlXml(
                "CN=ServiceA",
                "http://uri.etsi.org/TrstSvr/Svcstatus/revoked");

            // Invoke via reflection to test the private diffAndPublishRevocations path.
            // We use a minimal fetchAndRefresh stub instead — drive through buildSnapshotFromDoc
            // indirectly by calling the package-private helper we expose for testing.
            callDiffAndPublishRevocations(xml);

            ArgumentCaptor<TrustAnchorRevokedEvent> captor =
                ArgumentCaptor.forClass(TrustAnchorRevokedEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());
            assertThat(captor.getValue().getRevokedServiceIds()).contains("CN=ServiceA");
        }

        @Test
        @DisplayName("does not publish event when service was already revoked in previous snapshot")
        void noEvent_whenServiceAlreadyRevoked() throws Exception {
            Map<String, String> previous = Map.of(
                "CN=ServiceA",
                "http://uri.etsi.org/TrstSvr/Svcstatus/revoked");
            when(valueOps.get(TrustListService.LOTL_SNAPSHOT_KEY))
                .thenReturn(objectMapper.writeValueAsString(previous));

            String xml = buildLotlXml(
                "CN=ServiceA",
                "http://uri.etsi.org/TrstSvr/Svcstatus/revoked");

            callDiffAndPublishRevocations(xml);

            verify(eventPublisher, never()).publishEvent(any());
        }

        @Test
        @DisplayName("publishes event for 'withdrawn' status keyword")
        void publishesEvent_forWithdrawnStatus() throws Exception {
            when(valueOps.get(TrustListService.LOTL_SNAPSHOT_KEY)).thenReturn(null);

            String xml = buildLotlXml(
                "CN=ServiceB",
                "http://uri.etsi.org/TrstSvr/Svcstatus/withdrawn");

            callDiffAndPublishRevocations(xml);

            verify(eventPublisher).publishEvent(any(TrustAnchorRevokedEvent.class));
        }

        @Test
        @DisplayName("saves new snapshot to Redis without TTL after diff")
        void savesSnapshotToRedis() throws Exception {
            when(valueOps.get(TrustListService.LOTL_SNAPSHOT_KEY)).thenReturn(null);

            String xml = buildLotlXml(
                "CN=ServiceC",
                "http://uri.etsi.org/TrstSvr/Svcstatus/granted");

            callDiffAndPublishRevocations(xml);

            verify(valueOps).set(eq(TrustListService.LOTL_SNAPSHOT_KEY), anyString());
        }

        /** Helper: parse XML and invoke the diff logic via reflection. */
        private void callDiffAndPublishRevocations(String xml) throws Exception {
            var doc = TrustListService.createSafeDocumentBuilder()
                .parse(new java.io.ByteArrayInputStream(xml.getBytes()));
            var method = TrustListService.class.getDeclaredMethod(
                "diffAndPublishRevocations", org.w3c.dom.Document.class);
            method.setAccessible(true);
            method.invoke(trustListService, doc);
        }
    }

    // =========================================================================
    // TrustAlertNotificationService — fan-out and dedup
    // =========================================================================

    @Nested
    @DisplayName("TrustAlertNotificationService — email fan-out")
    class NotificationServiceTests {

        @Test
        @DisplayName("sends email to Growth tenant on revocation event")
        void sendsEmail_toGrowthTenant() {
            stubTenantQuery(List.of(
                Map.of("id", "tenant-1", "email", "cto@acme.com", "plan_name", "growth")));
            when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenReturn(Boolean.TRUE);

            notificationService.onTrustAnchorRevoked(
                new TrustAnchorRevokedEvent(List.of("CN=ServiceA"), java.time.Instant.now()));

            verify(brevoEmailService).sendTrustAnchorRevokedEmail(
                eq("cto@acme.com"), eq(List.of("CN=ServiceA")));
        }

        @Test
        @DisplayName("sends email to Scale tenant on revocation event")
        void sendsEmail_toScaleTenant() {
            stubTenantQuery(List.of(
                Map.of("id", "tenant-2", "email", "ops@bigco.eu", "plan_name", "scale")));
            when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenReturn(Boolean.TRUE);

            notificationService.onTrustAnchorRevoked(
                new TrustAnchorRevokedEvent(List.of("CN=TrustSvc"), java.time.Instant.now()));

            verify(brevoEmailService).sendTrustAnchorRevokedEmail(
                eq("ops@bigco.eu"), any());
        }

        @Test
        @DisplayName("does NOT send email to Starter tenant")
        void noEmail_forStarterTenant() {
            // Query returns empty because Starter is excluded by the SQL filter
            stubTenantQuery(List.of());

            notificationService.onTrustAnchorRevoked(
                new TrustAnchorRevokedEvent(List.of("CN=ServiceA"), java.time.Instant.now()));

            verify(brevoEmailService, never()).sendTrustAnchorRevokedEmail(anyString(), any());
        }

        @Test
        @DisplayName("dedup suppresses duplicate alert within 24 hours")
        void dedupSuppressesDuplicateAlert() {
            stubTenantQuery(List.of(
                Map.of("id", "tenant-1", "email", "cto@acme.com", "plan_name", "growth")));
            // setIfAbsent returns false → key already exists → skip
            when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenReturn(Boolean.FALSE);

            notificationService.onTrustAnchorRevoked(
                new TrustAnchorRevokedEvent(List.of("CN=ServiceA"), java.time.Instant.now()));

            verify(brevoEmailService, never()).sendTrustAnchorRevokedEmail(anyString(), any());
        }

        @Test
        @DisplayName("dedup key includes SHA-256 of sorted service IDs")
        void dedupKeyIncludesHash() {
            stubTenantQuery(List.of(
                Map.of("id", "tenant-1", "email", "cto@acme.com", "plan_name", "growth")));
            when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenReturn(Boolean.TRUE);

            List<String> ids = List.of("CN=ServiceB", "CN=ServiceA");
            notificationService.onTrustAnchorRevoked(
                new TrustAnchorRevokedEvent(ids, java.time.Instant.now()));

            String expectedHash = TrustAlertNotificationService.sha256OfSortedIds(ids);
            verify(valueOps).setIfAbsent(
                contains("tenant-1:" + expectedHash), anyString(), any(Duration.class));
        }

        /** Stubs the JDBC query used to fetch alert target tenants. */
        @SuppressWarnings("unchecked")
        private void stubTenantQuery(List<Map<String, Object>> rows) {
            when(jdbc.queryForList(anyString())).thenReturn(rows);
        }
    }

    // =========================================================================
    // sha256OfSortedIds — unit
    // =========================================================================

    @Nested
    @DisplayName("sha256OfSortedIds")
    class Sha256Tests {

        @Test
        @DisplayName("produces same hash regardless of input order")
        void hashIsOrderIndependent() {
            String h1 = TrustAlertNotificationService.sha256OfSortedIds(
                List.of("CN=A", "CN=B", "CN=C"));
            String h2 = TrustAlertNotificationService.sha256OfSortedIds(
                List.of("CN=C", "CN=A", "CN=B"));
            assertThat(h1).isEqualTo(h2);
        }

        @Test
        @DisplayName("different IDs produce different hashes")
        void differentIdsDifferentHash() {
            String h1 = TrustAlertNotificationService.sha256OfSortedIds(List.of("CN=A"));
            String h2 = TrustAlertNotificationService.sha256OfSortedIds(List.of("CN=B"));
            assertThat(h1).isNotEqualTo(h2);
        }
    }

    // =========================================================================
    // XML helper
    // =========================================================================

    /** Builds a minimal LOTL XML document with one TSPService entry. */
    private static String buildLotlXml(String subjectName, String status) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <TrustServiceStatusList xmlns="http://uri.etsi.org/02231/v2#">
              <TrustServiceProviderList>
                <TrustServiceProvider>
                  <TSPServices>
                    <TSPService>
                      <ServiceInformation>
                        <ServiceTypeIdentifier>http://uri.etsi.org/TrstSvr/Svctype/IdV</ServiceTypeIdentifier>
                        <ServiceStatus>%s</ServiceStatus>
                        <ServiceDigitalIdentity>
                          <X509SubjectName>%s</X509SubjectName>
                        </ServiceDigitalIdentity>
                      </ServiceInformation>
                    </TSPService>
                  </TSPServices>
                </TrustServiceProvider>
              </TrustServiceProviderList>
            </TrustServiceStatusList>
            """.formatted(status, subjectName);
    }
}
