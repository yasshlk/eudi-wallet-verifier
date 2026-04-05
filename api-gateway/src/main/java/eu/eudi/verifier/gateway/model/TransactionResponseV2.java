package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonTypeInfo(use = JsonTypeInfo.Id.DEDUCTION)
@JsonSubTypes({
    @JsonSubTypes.Type(TransactionResponseV2.TransactionByValueV2.class),
    @JsonSubTypes.Type(TransactionResponseV2.TransactionByReferenceV2.class)
})
public sealed interface TransactionResponseV2
    permits TransactionResponseV2.TransactionByValueV2, TransactionResponseV2.TransactionByReferenceV2 {

    String transactionId();
    String clientId();
    String authorizationRequestUri();

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record TransactionByValueV2(
        String transactionId,
        String clientId,
        String request,
        String authorizationRequestUri
    ) implements TransactionResponseV2 {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record TransactionByReferenceV2(
        String transactionId,
        String clientId,
        String requestUri,
        RequestUriMethod requestUriMethod,
        String authorizationRequestUri
    ) implements TransactionResponseV2 {}
}
