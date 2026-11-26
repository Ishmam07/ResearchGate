package com.researchconnect.service;

/**
 * Applies the retention policy to private affiliation verification images.
 */
public interface PrivateVerificationDocumentRetentionService {

    /**
     * Deletes image bytes for reviewed verification records whose retention
     * period has elapsed. Database metadata and review history are retained.
     *
     * @return number of document metadata rows marked as physically deleted
     */
    int deleteExpiredReviewedDocuments();
}
