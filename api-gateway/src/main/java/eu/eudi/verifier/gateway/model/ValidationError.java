package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ValidationError {
    MISSING_PRESENTATION_QUERY("MissingPresentationQuery"),
    MISSING_NONCE("MissingNonce"),
    INVALID_WALLET_RESPONSE_TEMPLATE("InvalidWalletResponseTemplate"),
    INVALID_TRANSACTION_DATA("InvalidTransactionData"),
    UNSUPPORTED_FORMAT("UnsupportedFormat"),
    INVALID_ISSUER_CHAIN("InvalidIssuerChain"),
    CONTAINS_BOTH_AUTH_REQUEST_URI_AND_SCHEME("ContainsBothAuthorizationRequestUriAndAuthorizationRequestScheme"),
    INVALID_AUTHORIZATION_REQUEST_URI("InvalidAuthorizationRequestUri"),
    INVALID_AUTHORIZATION_REQUEST_SCHEME("InvalidAuthorizationRequestScheme"),
    HAIP_SD_JWT_VC_OR_MSO_MDOC_MUST_BE_SUPPORTED("HaipNotSupported.SdJwtVcOrMsoMdocMustBeSupported"),
    HAIP_JWS_ALGORITHM_ES256_MUST_BE_SUPPORTED("HaipNotSupported.JwsAlgorithmES256MustBeSupported"),
    HAIP_CLIENT_ID_PREFIX_X509_HASH_MUST_BE_USED("HaipNotSupported.ClientIdPrefixX509HashMustBeUsed"),
    HAIP_SELF_SIGNED_CERTIFICATE_MUST_NOT_BE_USED("HaipNotSupported.SelfSignedCertificateMustNotBeUsed"),
    HAIP_ENCRYPTION_ALGORITHM_ECDH_ES_MUST_BE_SUPPORTED("HaipNotSupported.EncryptionAlgorithmECDHESMustBeSupported"),
    HAIP_ENCRYPTION_METHODS_A128_A256_GCM_MUST_BE_SUPPORTED("HaipNotSupported.EncryptionMethodsA128GCMAndA256GCMMustBeSupported"),
    HAIP_RESPONSE_MODE_DIRECT_POST_JWT_MUST_BE_USED("HaipNotSupported.ResponseModeDirectPostJwtMustBeUsed"),
    HAIP_AUTHORIZATION_REQUEST_MUST_BE_PROVIDED_BY_REFERENCE("HaipNotSupported.AuthorizationRequestMustBeProvidedByReference");

    private final String value;

    ValidationError(String value) { this.value = value; }

    @JsonValue
    public String getValue() { return value; }
}
