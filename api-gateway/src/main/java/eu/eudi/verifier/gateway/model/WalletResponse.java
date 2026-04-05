package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonTypeInfo(use = JsonTypeInfo.Id.DEDUCTION)
@JsonSubTypes({
    @JsonSubTypes.Type(WalletResponse.VpTokenWalletResponse.class),
    @JsonSubTypes.Type(WalletResponse.ErrorWalletResponse.class)
})
public sealed interface WalletResponse
    permits WalletResponse.VpTokenWalletResponse, WalletResponse.ErrorWalletResponse {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record VpTokenWalletResponse(
        Object vpToken
    ) implements WalletResponse {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ErrorWalletResponse(
        String error,
        String errorDescription
    ) implements WalletResponse {}
}
