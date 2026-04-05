package eu.eudi.verifier.gateway.service;

import eu.eudi.verifier.gateway.model.*;
import eu.eudi.verifier.gateway.security.ApiKeyResolver;
import eu.eudi.verifier.gateway.security.TenantContext;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

@Service
public class PresentationService {

    private static final Logger log = LoggerFactory.getLogger(PresentationService.class);

    private final ApiKeyResolver apiKeyResolver;
    private final QuotaService quotaService;
    private final MeterRegistry meterRegistry;

    public PresentationService(
            ApiKeyResolver apiKeyResolver,
            QuotaService quotaService,
            MeterRegistry meterRegistry) {
        this.apiKeyResolver = apiKeyResolver;
        this.quotaService = quotaService;
        this.meterRegistry = meterRegistry;
    }

    @Transactional
    public TransactionResponse initializeTransaction(String apiKey, InitTransaction request) {
        var tenant = resolveAndAuthorize(apiKey);
        quotaService.checkAndIncrement(tenant.tenantId());

        String transactionId = generateTransactionId();
        String clientId = "verifier-endpoint"; // TODO: from configuration

        log.info("Initializing transaction {} for tenant {} with jar_mode={}",
            transactionId, tenant.tenantId(),
            request.jarMode() != null ? request.jarMode() : "default");

        meterRegistry.counter("verifier.transactions.initiated", "tenant", tenant.tenantId()).increment();

        // TODO: Build actual OpenID4VP authorization request from DCQL query
        // TODO: Store transaction in database with tenant isolation (RLS)

        if (request.jarMode() == EmbedMode.BY_REFERENCE) {
            String requestUri = "/wallet/request.jwt/" + transactionId;
            RequestUriMethod method = request.requestUriMethod() != null
                ? request.requestUriMethod() : RequestUriMethod.GET;
            return new TransactionResponse.TransactionByReference(
                transactionId, clientId, requestUri, method);
        }

        String authRequest = "{}"; // TODO: generate real JWT authorization request
        return new TransactionResponse.TransactionByValue(
            transactionId, clientId, authRequest);
    }

    @Transactional
    public TransactionResponseV2 initializeTransactionV2(String apiKey, InitTransaction request) {
        var tenant = resolveAndAuthorize(apiKey);
        quotaService.checkAndIncrement(tenant.tenantId());

        String transactionId = generateTransactionId();
        String clientId = "verifier-endpoint";
        String authorizationRequestUri = "openid4vp://?" + transactionId; // TODO: build real URI

        log.info("Initializing transaction v2 {} for tenant {}", transactionId, tenant.tenantId());
        meterRegistry.counter("verifier.transactions.initiated", "tenant", tenant.tenantId(), "version", "v2").increment();

        // TODO: Build actual OpenID4VP authorization request

        if (request.jarMode() == EmbedMode.BY_REFERENCE) {
            String requestUri = "/wallet/request.jwt/" + transactionId;
            RequestUriMethod method = request.requestUriMethod() != null
                ? request.requestUriMethod() : RequestUriMethod.GET;
            return new TransactionResponseV2.TransactionByReferenceV2(
                transactionId, clientId, requestUri, method, authorizationRequestUri);
        }

        String authRequest = "{}";
        return new TransactionResponseV2.TransactionByValueV2(
            transactionId, clientId, authRequest, authorizationRequestUri);
    }

    public Optional<WalletResponse> getWalletResponse(String apiKey, String transactionId, String responseCode) {
        resolveAndAuthorize(apiKey);

        log.debug("Getting wallet response for transaction {}", transactionId);

        // TODO: Look up transaction from DB, check tenant isolation via RLS
        // TODO: If wallet has responded, return VpTokenWalletResponse with vp_token
        // TODO: If wallet returned error, return ErrorWalletResponse
        // TODO: If response_code provided (same-device), validate it
        // TODO: If no response yet, return empty
        return Optional.empty();
    }

    public Optional<PresentationEvents> getPresentationEvents(String apiKey, String transactionId) {
        resolveAndAuthorize(apiKey);

        log.debug("Getting events for transaction {}", transactionId);

        // TODO: Look up events from DB with tenant isolation
        return Optional.empty();
    }

    private TenantContext resolveAndAuthorize(String apiKey) {
        return apiKeyResolver.resolve(apiKey)
            .orElseThrow(() -> new UnauthorizedException("Invalid API key"));
    }

    private String generateTransactionId() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
