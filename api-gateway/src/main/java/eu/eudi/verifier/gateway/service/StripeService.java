package eu.eudi.verifier.gateway.service;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.*;
import com.stripe.model.billing.MeterEvent;
import com.stripe.param.*;
import com.stripe.param.billing.MeterEventCreateParams;
import eu.eudi.verifier.gateway.config.VerifierProperties;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Stripe Metered Billing integration.
 *
 * <p>Designed to be safe even when Stripe is not configured. All billing operations
 * degrade gracefully to no-ops or stubs when {@code STRIPE_SECRET_KEY} is absent.
 * Meter event reporting is async and will never block or fail a verification flow.
 */
@Service
public class StripeService {

    private static final Logger log = LoggerFactory.getLogger(StripeService.class);

    /** Pricing table: planName -> [baseFeeCents, includedCalls, overageCentsPerCall] */
    private static final Map<String, int[]> PLAN_PRICING = Map.of(
        "starter", new int[]{14900, 1000, 20},
        "growth",  new int[]{49900, 10000, 10},
        "scale",   new int[]{149900, 100000, 5}
    );

    private final VerifierProperties properties;
    private final JdbcTemplate jdbc;
    private final MeterRegistry meterRegistry;
    private final boolean stripeEnabled;

    public StripeService(
            VerifierProperties properties,
            JdbcTemplate jdbc,
            MeterRegistry meterRegistry) {
        this.properties = properties;
        this.jdbc = jdbc;
        this.meterRegistry = meterRegistry;
        String key = properties.stripe() != null ? properties.stripe().secretKey() : null;
        this.stripeEnabled = key != null && !key.isBlank();
        if (stripeEnabled) {
            Stripe.apiKey = key;
            log.info("Stripe integration enabled");
        } else {
            log.warn("Stripe secret key not configured — billing features disabled");
        }
    }

    // ── Return types ──────────────────────────────────────────────────────────

    public record StripeOnboardResult(
        String stripeCustomerId,
        String subscriptionId,
        String clientSecret
    ) {}

    public record UsageSummary(
        long currentCalls,
        long includedCalls,
        String planName
    ) {}

    public record CostBreakdown(
        int baseFeeCents,
        int includedCalls,
        int currentCalls,
        int overageCalls,
        int overageCostCents,
        int totalCostCents,
        String currency,
        String planName,
        double percentUsed
    ) {}

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Creates a Stripe customer and subscription for a new tenant.
     * Returns a stub result when Stripe is not configured (dev mode).
     */
    public StripeOnboardResult createCustomerAndSubscription(
            String tenantId, String email, String companyName, String planName) {

        if (!stripeEnabled) {
            log.warn("Stripe disabled — returning stub onboard result for tenant {}", tenantId);
            return new StripeOnboardResult("cus_stub_" + tenantId, "sub_stub_" + tenantId, null);
        }

        try {
            var customer = Customer.create(CustomerCreateParams.builder()
                .setEmail(email)
                .setName(companyName)
                .putMetadata("tenant_id", tenantId)
                .putMetadata("plan_name", planName)
                .build());

            String priceId = resolvePriceId(planName);
            var subParams = SubscriptionCreateParams.builder()
                .setCustomer(customer.getId())
                .addItem(SubscriptionCreateParams.Item.builder()
                    .setPrice(priceId)
                    .build())
                .setPaymentBehavior(SubscriptionCreateParams.PaymentBehavior.DEFAULT_INCOMPLETE)
                .setPaymentSettings(SubscriptionCreateParams.PaymentSettings.builder()
                    .setSaveDefaultPaymentMethod(
                        SubscriptionCreateParams.PaymentSettings.SaveDefaultPaymentMethod.ON_SUBSCRIPTION)
                    .build())
                .addExpand("latest_invoice.payment_intent")
                .build();

            var subscription = Subscription.create(subParams);
            String clientSecret = extractClientSecret(subscription);

            log.info("Stripe customer+subscription created: customer={} subscription={} tenant={}",
                customer.getId(), subscription.getId(), tenantId);
            meterRegistry.counter("eudi.stripe.subscriptions.created", "plan", planName).increment();

            return new StripeOnboardResult(customer.getId(), subscription.getId(), clientSecret);

        } catch (StripeException e) {
            log.error("Stripe onboarding failed for tenant {}: {}", tenantId, e.getMessage());
            throw new IllegalStateException("Stripe onboarding failed: " + e.getMessage(), e);
        }
    }

    /**
     * Reports a single verification event to Stripe Meter — fire-and-forget.
     * Never throws; errors are logged and metered but do not affect the caller.
     */
    @Async("stripeTaskExecutor")
    public void reportVerificationEvent(String stripeCustomerId, String tenantId) {
        if (!stripeEnabled || stripeCustomerId == null || stripeCustomerId.isBlank()) {
            return;
        }
        try {
            String meterId = properties.stripe().meterId();
            if (meterId == null || meterId.isBlank()) {
                return;
            }
            MeterEvent.create(MeterEventCreateParams.builder()
                .setEventName(meterId)
                .putPayload("stripe_customer_id", stripeCustomerId)
                .putPayload("value", "1")
                .build());

            log.debug("Stripe meter event reported: customer={} tenant={}", stripeCustomerId, tenantId);
            meterRegistry.counter("eudi.stripe.meter_events.reported", "tenant", tenantId).increment();
        } catch (Exception e) {
            // NEVER let Stripe errors fail a verification
            log.warn("Stripe meter event failed for tenant={} customer={}: {}",
                tenantId, stripeCustomerId, e.getMessage());
            meterRegistry.counter("eudi.stripe.meter_events.failed", "tenant", tenantId).increment();
        }
    }

    /**
     * Calculates a cost breakdown for a given plan and call count.
     * Pure computation — no Stripe API call required.
     */
    public CostBreakdown calculateCostBreakdown(String planName, int callCount) {
        int[] pricing = PLAN_PRICING.getOrDefault(planName, PLAN_PRICING.get("starter"));
        int baseFeeCents = pricing[0];
        int includedCalls = pricing[1];
        int overageCentsPerCall = pricing[2];

        int overageCalls = Math.max(0, callCount - includedCalls);
        int overageCostCents = overageCalls * overageCentsPerCall;
        int totalCostCents = baseFeeCents + overageCostCents;
        double percentUsed = includedCalls > 0
            ? Math.min(100.0, (double) callCount / includedCalls * 100.0) : 0.0;

        return new CostBreakdown(
            baseFeeCents, includedCalls, callCount,
            overageCalls, overageCostCents, totalCostCents,
            "eur", planName, percentUsed
        );
    }

    /** Syncs the last 12 Stripe invoices into the local invoices table. */
    public void syncInvoices(String stripeCustomerId, String tenantId) {
        if (!stripeEnabled || stripeCustomerId == null) return;
        try {
            var invoices = Invoice.list(InvoiceListParams.builder()
                .setCustomer(stripeCustomerId)
                .setLimit(12L)
                .build());

            for (Invoice invoice : invoices.getData()) {
                upsertInvoice(tenantId, invoice);
            }
            log.info("Synced {} invoices for tenant={}", invoices.getData().size(), tenantId);
        } catch (StripeException e) {
            log.warn("Invoice sync failed for tenant={}: {}", tenantId, e.getMessage());
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private String resolvePriceId(String planName) {
        if (properties.stripe().planPriceIds() != null) {
            String priceId = properties.stripe().planPriceIds().get(planName);
            if (priceId != null && !priceId.isBlank()) return priceId;
        }
        throw new IllegalArgumentException("No Stripe price ID configured for plan: " + planName);
    }

    private String extractClientSecret(Subscription subscription) {
        try {
            var latestInvoice = subscription.getLatestInvoiceObject();
            if (latestInvoice != null) {
                var paymentIntent = latestInvoice.getPaymentIntentObject();
                if (paymentIntent != null) return paymentIntent.getClientSecret();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void upsertInvoice(String tenantId, Invoice invoice) {
        jdbc.update("""
            INSERT INTO invoices
                (tenant_id, stripe_invoice_id, amount_cents, currency, status,
                 period_start, period_end, invoice_pdf_url, hosted_invoice_url)
            VALUES (?::uuid, ?, ?, ?, ?, to_timestamp(?), to_timestamp(?), ?, ?)
            ON CONFLICT (stripe_invoice_id) DO UPDATE SET
                status = EXCLUDED.status,
                invoice_pdf_url = EXCLUDED.invoice_pdf_url,
                hosted_invoice_url = EXCLUDED.hosted_invoice_url
            """,
            tenantId,
            invoice.getId(),
            invoice.getAmountDue() != null ? invoice.getAmountDue().intValue() : 0,
            invoice.getCurrency() != null ? invoice.getCurrency() : "eur",
            invoice.getStatus(),
            invoice.getPeriodStart(),
            invoice.getPeriodEnd(),
            invoice.getInvoicePdf(),
            invoice.getHostedInvoiceUrl()
        );
    }
}
