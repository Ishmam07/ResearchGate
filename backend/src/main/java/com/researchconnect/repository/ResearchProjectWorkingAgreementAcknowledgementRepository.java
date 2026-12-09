package com.researchconnect.repository;
import com.researchconnect.entity.ResearchProjectWorkingAgreementAcknowledgement;
import com.researchconnect.enums.ProjectAgreementAcknowledgementStatus;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface ResearchProjectWorkingAgreementAcknowledgementRepository extends JpaRepository<ResearchProjectWorkingAgreementAcknowledgement,UUID> {
 @EntityGraph(attributePaths={"agreement","project","member"}) Optional<ResearchProjectWorkingAgreementAcknowledgement> findByAgreement_IdAndMember_Id(UUID agreementId,UUID memberId);
 @EntityGraph(attributePaths={"agreement","project","member"}) List<ResearchProjectWorkingAgreementAcknowledgement> findAllByAgreement_IdOrderByActedAtAsc(UUID agreementId);
 long countByAgreement_IdAndStatus(UUID agreementId,ProjectAgreementAcknowledgementStatus status);
 long countByAgreement_Id(UUID agreementId);
}
