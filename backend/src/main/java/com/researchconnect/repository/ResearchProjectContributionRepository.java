package com.researchconnect.repository;
import com.researchconnect.entity.ResearchProjectContribution;
import com.researchconnect.enums.ProjectContributionCategory;
import com.researchconnect.enums.ProjectContributionStatus;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface ResearchProjectContributionRepository extends JpaRepository<ResearchProjectContribution,UUID> {
 @EntityGraph(attributePaths={"project","contributor","relatedTask","relatedResponsibility","relatedMilestone","reviewedBy"})
 @Query("SELECT c FROM ResearchProjectContribution c WHERE c.project.id=:projectId AND (:status IS NULL OR c.status=:status) AND (:category IS NULL OR c.category=:category) AND (:contributorId IS NULL OR c.contributor.id=:contributorId)")
 Page<ResearchProjectContribution> findProjectContributions(@Param("projectId") UUID projectId,@Param("status") ProjectContributionStatus status,@Param("category") ProjectContributionCategory category,@Param("contributorId") UUID contributorId,Pageable pageable);
 @EntityGraph(attributePaths={"project","contributor","relatedTask","relatedResponsibility","relatedMilestone","reviewedBy"}) Optional<ResearchProjectContribution> findByIdAndProject_Id(UUID id,UUID projectId);
 @Query(value="SELECT c.contributor_user_id, u.username, COUNT(*), COUNT(*) FILTER (WHERE c.status='SUBMITTED'), COUNT(*) FILTER (WHERE c.status='ACKNOWLEDGED'), COUNT(*) FILTER (WHERE c.status='REJECTED'), COUNT(*) FILTER (WHERE c.status='DISPUTED') FROM research_project_contributions c JOIN users u ON u.id=c.contributor_user_id WHERE c.project_id=:projectId GROUP BY c.contributor_user_id,u.username ORDER BY u.username",nativeQuery=true)
 List<Object[]> summarizeByProjectId(@Param("projectId") UUID projectId);
}
