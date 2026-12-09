package com.researchconnect.repository;
import com.researchconnect.entity.ResearchProjectResponsibility;
import com.researchconnect.enums.ProjectResponsibilityStatus;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface ResearchProjectResponsibilityRepository extends JpaRepository<ResearchProjectResponsibility, UUID> {
 @EntityGraph(attributePaths={"project","assignee","createdBy"})
 @Query("SELECT r FROM ResearchProjectResponsibility r WHERE r.project.id=:projectId AND (:status IS NULL OR r.status=:status) AND (:assigneeId IS NULL OR r.assignee.id=:assigneeId)")
 Page<ResearchProjectResponsibility> findProjectResponsibilities(@Param("projectId") UUID projectId,@Param("status") ProjectResponsibilityStatus status,@Param("assigneeId") UUID assigneeId,Pageable pageable);
 @EntityGraph(attributePaths={"project","assignee","createdBy"}) Optional<ResearchProjectResponsibility> findByIdAndProject_Id(UUID id,UUID projectId);
 List<ResearchProjectResponsibility> findAllByProject_IdAndStatusIn(UUID projectId,Collection<ProjectResponsibilityStatus> statuses);
 boolean existsByProject_IdAndAssignee_IdAndStatusIn(UUID projectId,UUID assigneeId,Collection<ProjectResponsibilityStatus> statuses);
}
