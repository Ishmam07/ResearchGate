package com.researchconnect.repository;
import com.researchconnect.entity.ResearchProjectWorkingAgreement;
import com.researchconnect.enums.ProjectWorkingAgreementStatus;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface ResearchProjectWorkingAgreementRepository extends JpaRepository<ResearchProjectWorkingAgreement,UUID> {
 @EntityGraph(attributePaths={"project","createdBy"}) Optional<ResearchProjectWorkingAgreement> findTopByProject_IdAndStatusOrderByVersionNumberDesc(UUID projectId,ProjectWorkingAgreementStatus status);
 @EntityGraph(attributePaths={"project","createdBy"}) List<ResearchProjectWorkingAgreement> findAllByProject_IdOrderByVersionNumberDesc(UUID projectId);
 @EntityGraph(attributePaths={"project","createdBy"}) Optional<ResearchProjectWorkingAgreement> findByIdAndProject_Id(UUID id,UUID projectId);
 @Query("SELECT COALESCE(MAX(a.versionNumber),0) FROM ResearchProjectWorkingAgreement a WHERE a.project.id=:projectId") int findMaxVersionNumber(@Param("projectId") UUID projectId);
}
