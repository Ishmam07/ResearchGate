package com.researchconnect.repository;

import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResearchProjectMemberRepository extends JpaRepository<ResearchProjectMember, UUID> {

    boolean existsByProject_IdAndMember_IdAndStatus(
            UUID projectId, UUID memberId, ResearchProjectMembershipStatus status
    );

    long countByProject_IdAndMember_IdAndStatus(
            UUID projectId, UUID memberId, ResearchProjectMembershipStatus status
    );

    @EntityGraph(attributePaths = {"member", "memberAffiliation", "invitation", "project"})
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.project.id = :projectId
              AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
              AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
            ORDER BY member.joinedAt ASC, member.id ASC
            """)
    List<ResearchProjectMember> findActiveMembersByProjectId(@Param("projectId") UUID projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"member", "memberAffiliation", "invitation", "project"})
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.id = :memberId
              AND member.project.id = :projectId
              AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
            """)
    Optional<ResearchProjectMember> findActiveMemberForUpdate(
            @Param("memberId") UUID memberId,
            @Param("projectId") UUID projectId
    );
}
