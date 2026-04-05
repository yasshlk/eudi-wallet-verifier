package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InitTransaction(
    @NotNull Object dcqlQuery,
    @NotNull String nonce,
    ResponseMode responseMode,
    EmbedMode jarMode,
    RequestUriMethod requestUriMethod,
    String walletResponseRedirectUriTemplate,
    List<TransactionData> transactionData,
    String issuerChain,
    String authorizationRequestScheme,
    String authorizationRequestUri,
    Profile profile
) {}
