package com.researchconnect.repository;
import jakarta.persistence.LockModeType;
import com.researchconnect.entity.ResearchProjectTask;
import com.researchconnect.enums.ProjectTaskPriority;
import com.researchconnect.enums.ProjectTaskStatus;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface ResearchProjectTaskRepository extends JpaRepository<ResearchProjectTask,UUID> {
 @EntityGraph(attributePaths={"project","responsibility","milestone","assignee","createdBy"})
 @Query("SELECT t FROM ResearchProjectTask t WHERE t.project.id=:projectId AND (:status IS NULL OR t.status=:status) AND (:priority IS NULL OR t.priority=:priority) AND (:assigneeId IS NULL OR t.assignee.id=:assigneeId) AND (:responsibilityId IS NULL OR t.responsibility.id=:responsibilityId) AND (:milestoneId IS NULL OR t.milestone.id=:milestoneId)")
 Page<ResearchProjectTask> findProjectTasks(@Param("projectId") UUID projectId,@Param("status") ProjectTaskStatus status,@Param("priority") ProjectTaskPriority priority,@Param("assigneeId") UUID assigneeId,@Param("responsibilityId") UUID responsibilityId,@Param("milestoneId") UUID milestoneId,Pageable pageable);
 List<ResearchProjectTask> findAllByProject_IdAndStatusIn(UUID projectId,Collection<ProjectTaskStatus> statuses);
 List<ResearchProjectTask> findAllByResponsibility_IdAndStatusIn(UUID responsibilityId,Collection<ProjectTaskStatus> statuses);
 boolean existsByResponsibility_IdAndStatusIn(UUID responsibilityId,Collection<ProjectTaskStatus> statuses);
 @EntityGraph(attributePaths={"project","responsibility","milestone","assignee","createdBy"}) Optional<ResearchProjectTask> findByIdAndProject_Id(UUID id,UUID projectId);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("SELECT t FROM ResearchProjectTask t WHERE t.id=:id AND t.project.id=:projectId")
 Optional<ResearchProjectTask> findByIdAndProject_IdForUpdate(@Param("id") UUID id, @Param("projectId") UUID projectId);
}
