package com.researchconnect.repository;

import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityApplicationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OpportunityApplicationRepository
        extends JpaRepository<OpportunityApplication, UUID> {

    boolean existsByOpportunity_IdAndApplicant_Id(
            UUID opportunityId,
            UUID applicantId
    );

    boolean existsByOpportunity_IdAndApplicant_IdAndStatusIn(
            UUID opportunityId,
            UUID applicantId,
            Collection<OpportunityApplicationStatus> statuses
    );

    @EntityGraph(attributePaths = {"opportunity", "opportunityRole", "applicant", "applicantAffiliation"})
    List<OpportunityApplication> findAllByOpportunity_IdAndStatus(
            UUID opportunityId, OpportunityApplicationStatus status
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "applicant",
            "applicantAffiliation"
    })
    @Query("""
            SELECT application
            FROM OpportunityApplication application
            WHERE application.applicant.id = :applicantId
              AND (
                    :status IS NULL
                    OR application.status = :status
              )
            """)
    Page<OpportunityApplication> findApplicantApplications(
            @Param("applicantId") UUID applicantId,
            @Param("status") OpportunityApplicationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "applicant",
            "applicantAffiliation"
    })
    @Query("""
            SELECT application
            FROM OpportunityApplication application
            WHERE application.opportunity.id = :opportunityId
              AND application.opportunity.creator.id = :creatorId
              AND (
                    :status IS NULL
                    OR application.status = :status
              )
            """)
    Page<OpportunityApplication> findCreatorApplications(
            @Param("opportunityId") UUID opportunityId,
            @Param("creatorId") UUID creatorId,
            @Param("status") OpportunityApplicationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "applicant",
            "applicantAffiliation"
    })
    @Query("""
            SELECT application
            FROM OpportunityApplication application
            JOIN application.opportunity opportunity
            JOIN opportunity.creatorAffiliation creatorAffiliation
            WHERE opportunity.creator.id = :creatorId
              AND creatorAffiliation.institutionCode = :institutionCode
              AND creatorAffiliation.verificationStatus = :verificationStatus
              AND creatorAffiliation.isCurrent = true
              AND creatorAffiliation.affiliationType IN :affiliationTypes
              AND (
                    :status IS NULL
                    OR application.status = :status
              )
            """)
    Page<OpportunityApplication> findReceivedApplications(
            @Param("creatorId") UUID creatorId,
            @Param("institutionCode") String institutionCode,
            @Param("verificationStatus") AffiliationVerificationStatus verificationStatus,
            @Param("affiliationTypes") Collection<AffiliationType> affiliationTypes,
            @Param("status") OpportunityApplicationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "applicant",
            "applicantAffiliation"
    })
    Optional<OpportunityApplication> findByIdAndApplicant_Id(
            UUID applicationId,
            UUID applicantId
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "applicant",
            "applicantAffiliation"
    })
    Optional<OpportunityApplication>
    findByIdAndOpportunity_IdAndOpportunity_Creator_Id(
            UUID applicationId,
            UUID opportunityId,
            UUID creatorId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT application
            FROM OpportunityApplication application
            WHERE application.id = :applicationId
              AND application.opportunity.id = :opportunityId
            """)
    Optional<OpportunityApplication> findByIdAndOpportunityIdForUpdate(
            @Param("applicationId") UUID applicationId,
            @Param("opportunityId") UUID opportunityId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT application
            FROM OpportunityApplication application
            WHERE application.id = :applicationId
              AND application.applicant.id = :applicantId
            """)
    Optional<OpportunityApplication> findByIdAndApplicantIdForUpdate(
            @Param("applicationId") UUID applicationId,
            @Param("applicantId") UUID applicantId
    );
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {
            "opportunity", "opportunity.creator", "applicant", "opportunityRole", "applicantAffiliation"
    })
    @Query("SELECT application FROM OpportunityApplication application WHERE application.id = :applicationId")
    Optional<OpportunityApplication> findByIdForUpdate(
            @Param("applicationId") UUID applicationId
    );
}
