package com.researchconnect.repository;

import com.researchconnect.entity.ResearchProjectTaskSubmission;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResearchProjectTaskSubmissionRepository extends JpaRepository<ResearchProjectTaskSubmission, UUID> {
    @EntityGraph(attributePaths = {"task", "project", "submittedBy", "reviewedBy"})
    List<ResearchProjectTaskSubmission> findByTask_IdAndProject_IdOrderBySubmittedAtDescIdDesc(
            UUID taskId, UUID projectId, Pageable pageable);

    @EntityGraph(attributePaths = {"task", "project", "submittedBy", "reviewedBy"})
    Optional<ResearchProjectTaskSubmission> findByIdAndTask_IdAndProject_Id(UUID id, UUID taskId, UUID projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select submission from ResearchProjectTaskSubmission submission where submission.id = :id and submission.task.id = :taskId and submission.project.id = :projectId")
    Optional<ResearchProjectTaskSubmission> findForUpdate(@Param("id") UUID id, @Param("taskId") UUID taskId, @Param("projectId") UUID projectId);

    @EntityGraph(attributePaths = {"task", "project", "submittedBy", "reviewedBy"})
    Optional<ResearchProjectTaskSubmission> findTopByTask_IdOrderBySubmittedAtDescIdDesc(UUID taskId);
}
