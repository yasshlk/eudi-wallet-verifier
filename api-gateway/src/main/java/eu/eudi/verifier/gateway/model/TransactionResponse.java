package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonTypeInfo(use = JsonTypeInfo.Id.DEDUCTION)
@JsonSubTypes({
    @JsonSubTypes.Type(TransactionResponse.TransactionByValue.class),
    @JsonSubTypes.Type(TransactionResponse.TransactionByReference.class)
})
public sealed interface TransactionResponse
    permits TransactionResponse.TransactionByValue, TransactionResponse.TransactionByReference {

    String transactionId();
    String clientId();

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record TransactionByValue(
        String transactionId,
        String clientId,
        String request
    ) implements TransactionResponse {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record TransactionByReference(
        String transactionId,
        String clientId,
        String requestUri,
        RequestUriMethod requestUriMethod
    ) implements TransactionResponse {}
}
