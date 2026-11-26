-- =========================================================
-- V15: PRIVATE AFFILIATION VERIFICATION DOCUMENTS
-- ResearchConnect DIU
-- PostgreSQL
-- =========================================================

-- Store document metadata only.
-- Actual image bytes are stored outside the public web root.

CREATE TABLE verification_documents (

    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    verification_record_id UUID NOT NULL,

    storage_key UUID NOT NULL,

    content_type VARCHAR(32) NOT NULL,

    file_size_bytes BIGINT NOT NULL,

    sha256_hex CHAR(64) NOT NULL,

    uploaded_by_user_id UUID NOT NULL,

    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    deleted_at TIMESTAMPTZ,

    CONSTRAINT fk_verification_documents_record
        FOREIGN KEY (verification_record_id)
        REFERENCES verification_records(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_verification_documents_uploader
        FOREIGN KEY (uploaded_by_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT uq_verification_documents_record
        UNIQUE (verification_record_id),

    CONSTRAINT uq_verification_documents_storage_key
        UNIQUE (storage_key),

    CONSTRAINT ck_verification_documents_content_type
        CHECK (
            content_type IN (
                'image/jpeg',
                'image/png'
            )
        ),

    CONSTRAINT ck_verification_documents_file_size
        CHECK (
            file_size_bytes > 0
            AND file_size_bytes <= 5242880
        ),

    CONSTRAINT ck_verification_documents_sha256
        CHECK (
            sha256_hex ~ '^[0-9a-f]{64}$'
        ),

    CONSTRAINT ck_verification_documents_deleted_at
        CHECK (
            deleted_at IS NULL
            OR deleted_at >= uploaded_at
        )
);


CREATE INDEX idx_verification_documents_uploader
    ON verification_documents (uploaded_by_user_id);


CREATE INDEX idx_verification_documents_uploaded_at
    ON verification_documents (uploaded_at);


COMMENT ON TABLE verification_documents IS
    'Private metadata for university affiliation verification images. Image bytes are stored outside public web resources.';

COMMENT ON COLUMN verification_documents.storage_key IS
    'Random server-generated identifier. Never contains a user-supplied filename or public URL.';

COMMENT ON COLUMN verification_documents.sha256_hex IS
    'SHA-256 checksum of the normalized stored image.';

COMMENT ON COLUMN verification_documents.deleted_at IS
    'Timestamp when the private image bytes are deleted while metadata is retained.';


-- =========================================================
-- END OF V15
-- =========================================================
