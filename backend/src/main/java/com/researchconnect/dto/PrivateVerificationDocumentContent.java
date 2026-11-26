package com.researchconnect.dto;

import java.util.Objects;

public record PrivateVerificationDocumentContent(

        byte[] bytes,

        String contentType

) {

    public PrivateVerificationDocumentContent {
        bytes = Objects.requireNonNull(bytes, "Document bytes are required.")
                .clone();

        contentType = Objects.requireNonNull(
                contentType,
                "Document content type is required."
        );
    }

    // Return a copy instead of exposing the internal byte array.

    public byte[] bytes() {
        return bytes.clone();
    }
}