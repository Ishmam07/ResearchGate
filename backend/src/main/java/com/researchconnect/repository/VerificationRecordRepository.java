
package com.researchconnect.repository;

import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VerificationRecordRepository
        extends JpaRepository<VerificationRecord, UUID> {

    List<VerificationRecord> findAllByUser_IdOrderByCreatedAtDesc(
            UUID userId
    );

    List<VerificationRecord>
    findAllByUser_IdAndStatusOrderByCreatedAtDesc(
            UUID userId,
            VerificationStatus status
    );

    List<VerificationRecord>
    findAllByAffiliation_IdAndStatusOrderByCreatedAtDesc(
            UUID affiliationId,
            VerificationStatus status
    );
}
