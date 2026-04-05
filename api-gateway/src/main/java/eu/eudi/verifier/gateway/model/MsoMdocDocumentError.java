package eu.eudi.verifier.gateway.model;

public enum MsoMdocDocumentError {
    MissingValidityInfo,
    ExpiredValidityInfo,
    IssuerKeyIsNotEC,
    InvalidIssuerSignature,
    X5CNotTrusted,
    DocumentTypeNotMatching,
    InvalidIssuerSignedItems,
    NoMatchingX5CValidator,
    DocumentHasBeenRevoked,
    DeviceKeyIsNotEC,
    DeviceKeyNotAuthorizedToSignItems,
    DevicePublicKeyCannotBeParsed,
    InvalidDeviceSignature,
    MissingDeviceSigned
}
