-- =========================================================
-- V16: USE VARCHAR FOR VERIFICATION DOCUMENT CHECKSUM
-- =========================================================

-- Remove the old constraint before changing the column type.

ALTER TABLE verification_documents
    DROP CONSTRAINT ck_verification_documents_sha256;

-- CHAR(64) pads values with spaces.
-- BTRIM removes those spaces during conversion.

ALTER TABLE verification_documents
    ALTER COLUMN sha256_hex
    TYPE VARCHAR(64)
    USING BTRIM(sha256_hex)::VARCHAR(64);

-- Maintain strict SHA-256 hexadecimal validation.

ALTER TABLE verification_documents
    ADD CONSTRAINT ck_verification_documents_sha256
    CHECK (
        sha256_hex ~ '^[0-9a-f]{64}$'
    );

COMMENT ON COLUMN verification_documents.sha256_hex IS
    'SHA-256 checksum of the normalized stored image.';

-- =========================================================
-- END OF V16
-- =========================================================
