package com.researchconnect.repository;
import com.researchconnect.entity.ResearchProjectContributionEvent;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ResearchProjectContributionEventRepository extends JpaRepository<ResearchProjectContributionEvent,UUID> {
 Page<ResearchProjectContributionEvent> findAllByContribution_IdOrderByCreatedAtDescIdDesc(UUID contributionId,Pageable pageable);
}
