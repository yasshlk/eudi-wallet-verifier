package eu.eudi.verifier.gateway.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.List;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = MsoMdocValidationFailure.DecodingFailure.class, name = "CannotBeDecoded"),
    @JsonSubTypes.Type(value = MsoMdocValidationFailure.StatusFailure.class, name = "NotOkDeviceResponseStatus"),
    @JsonSubTypes.Type(value = MsoMdocValidationFailure.DocumentValidationFailure.class, name = "InvalidDocuments"),
    @JsonSubTypes.Type(value = MsoMdocValidationFailure.InvalidIssuerChainFailure.class, name = "InvalidIssuerChain")
})
public sealed interface MsoMdocValidationFailure
    permits MsoMdocValidationFailure.DecodingFailure,
            MsoMdocValidationFailure.StatusFailure,
            MsoMdocValidationFailure.DocumentValidationFailure,
            MsoMdocValidationFailure.InvalidIssuerChainFailure {

    record DecodingFailure() implements MsoMdocValidationFailure {}

    record StatusFailure(int deviceResponseStatus) implements MsoMdocValidationFailure {}

    record DocumentValidationFailure(
        List<MsoMdocInvalidDocument> invalidDocuments
    ) implements MsoMdocValidationFailure {}

    record InvalidIssuerChainFailure() implements MsoMdocValidationFailure {}
}
