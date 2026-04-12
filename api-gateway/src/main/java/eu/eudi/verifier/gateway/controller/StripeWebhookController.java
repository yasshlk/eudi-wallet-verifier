package eu.eudi.verifier.gateway.controller;

import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.*;
import com.stripe.net.Webhook;
import eu.eudi.verifier.gateway.config.VerifierProperties;
import eu.eudi.verifier.gateway.service.BrevoEmailService;
import eu.eudi.verifier.gateway.service.StripeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/**
 * Receives and processes Stripe webhook events.
 *
 * <p>Always returns HTTP 200 to Stripe once signature verification passes, even if
 * internal processing fails, to prevent unbounded retries for non-transient errors.
 * All paths are idempotent via {@code ON CONFLICT … DO UPDATE}.
 */
@RestController
@RequestMapping("/internal/stripe")
public class StripeWebhookController {

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookController.class);

    private final VerifierProperties properties;
    private final JdbcTemplate jdbc;
    private final StripeService stripeService;
    private final BrevoEmailService brevoEmailService;

    public StripeWebhookController(
            VerifierProperties properties,
            JdbcTemplate jdbc,
            StripeService stripeService,
            BrevoEmailService brevoEmailService) {
        this.properties = properties;
        this.jdbc = jdbc;
        this.stripeService = stripeService;
        this.brevoEmailService = brevoEmailService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {

        String webhookSecret = properties.stripe() != null
            ? properties.stripe().webhookSecret() : null;

        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.warn("Stripe webhook secret not configured — rejecting event");
            return ResponseEntity.badRequest().body("Webhook secret not configured");
        }

        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            log.warn("Stripe signature verification failed: {}", e.getMessage());
            return ResponseEntity.badRequest().body("Invalid signature");
        }

        try {
            processEvent(event);
        } catch (Exception e) {
            // Always 200 to Stripe to prevent retries for processing errors
            log.error("Error processing Stripe event {}: {}", event.getType(), e.getMessage());
        }

        return ResponseEntity.ok("ok");
    }

    // ── Event routing ─────────────────────────────────────────────────────────

    private void processEvent(Event event) {
        log.info("Processing Stripe event: type={} id={}", event.getType(), event.getId());

        switch (event.getType()) {
            case "customer.subscription.created", "customer.subscription.updated" -> {
                var sub = (Subscription) event.getDataObjectDeserializer()
                    .getObject().orElseThrow();
                handleSubscriptionCreated(sub);
            }
            case "customer.subscription.deleted" -> {
                var sub = (Subscription) event.getDataObjectDeserializer()
                    .getObject().orElseThrow();
                handleSubscriptionDeleted(sub);
            }
            case "invoice.paid" -> {
                var invoice = (Invoice) event.getDataObjectDeserializer()
                    .getObject().orElseThrow();
                handleInvoicePaid(invoice);
            }
            case "invoice.payment_failed" -> {
                var invoice = (Invoice) event.getDataObjectDeserializer()
                    .getObject().orElseThrow();
                handlePaymentFailed(invoice);
            }
            case "invoice.finalized" -> {
                var invoice = (Invoice) event.getDataObjectDeserializer()
                    .getObject().orElseThrow();
                handleInvoiceFinalized(invoice);
            }
            default -> log.debug("Unhandled Stripe event type: {}", event.getType());
        }
    }

    // ── Event handlers ────────────────────────────────────────────────────────

    private void handleSubscriptionCreated(Subscription sub) {
        String customerId = sub.getCustomer();
        String subscriptionId = sub.getId();
        jdbc.update("""
            UPDATE tenants SET stripe_subscription_id = ?, suspended_at = NULL
            WHERE stripe_customer_id = ?
            """, subscriptionId, customerId);
        log.info("Subscription updated: customer={} subscription={}", customerId, subscriptionId);
    }

    private void handleSubscriptionDeleted(Subscription sub) {
        String customerId = sub.getCustomer();
        jdbc.update("""
            UPDATE tenants SET suspended_at = NOW(),
                suspended_reason = 'subscription_cancelled'
            WHERE stripe_customer_id = ?
            """, customerId);
        log.warn("Subscription cancelled — tenant suspended: customer={}", customerId);
    }

    private void handleInvoicePaid(Invoice invoice) {
        String customerId = invoice.getCustomer();
        jdbc.update("""
            UPDATE tenants SET suspended_at = NULL, suspended_reason = NULL
            WHERE stripe_customer_id = ?
            """, customerId);
        syncInvoiceToDb(invoice, customerId);
        log.info("Invoice paid: customer={} invoice={}", customerId, invoice.getId());
    }

    private void handlePaymentFailed(Invoice invoice) {
        String customerId = invoice.getCustomer();
        jdbc.update("""
            UPDATE tenants SET suspended_at = NOW(),
                suspended_reason = 'payment_failed'
            WHERE stripe_customer_id = ?
            """, customerId);
        log.warn("Payment failed — tenant suspended: customer={} invoice={}",
            customerId, invoice.getId());

        // Send payment-failed notification email (async, non-blocking)
        try {
            var rows = jdbc.queryForList("""
                SELECT email, name, plan_name FROM tenants
                WHERE stripe_customer_id = ?
                """, customerId);
            if (!rows.isEmpty()) {
                var row = rows.get(0);
                String email    = row.get("email") != null ? row.get("email").toString() : null;
                String name     = row.get("name") != null ? row.get("name").toString() : "";
                String planName = row.get("plan_name") != null ? row.get("plan_name").toString() : "starter";
                if (email != null && !email.isBlank()) {
                    brevoEmailService.sendPaymentFailedEmail(email, name, planName);
                }
            }
        } catch (Exception ex) {
            log.error("Failed to send payment-failed email: customer={}: {}", customerId, ex.getMessage());
        }
    }

    private void handleInvoiceFinalized(Invoice invoice) {
        syncInvoiceToDb(invoice, invoice.getCustomer());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void syncInvoiceToDb(Invoice invoice, String customerId) {
        var rows = jdbc.queryForList(
            "SELECT id FROM tenants WHERE stripe_customer_id = ?", customerId);
        if (rows.isEmpty()) {
            log.warn("No tenant found for Stripe customer: {}", customerId);
            return;
        }
        String tenantId = rows.get(0).get("id").toString();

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
            tenantId, invoice.getId(),
            invoice.getAmountDue() != null ? invoice.getAmountDue().intValue() : 0,
            invoice.getCurrency() != null ? invoice.getCurrency() : "eur",
            invoice.getStatus(),
            invoice.getPeriodStart(), invoice.getPeriodEnd(),
            invoice.getInvoicePdf(), invoice.getHostedInvoiceUrl()
        );
    }
}
