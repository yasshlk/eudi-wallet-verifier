package eu.eudi.verifier.gateway.model;

public record TransactionInitResponse(
    String transactionId,
    String requestUri,
    String qrCodeBase64
) {}
