package com.researchconnect.repository;
import com.researchconnect.entity.ResearchProjectResponsibilityEvent;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ResearchProjectResponsibilityEventRepository extends JpaRepository<ResearchProjectResponsibilityEvent,UUID> {
 Page<ResearchProjectResponsibilityEvent> findAllByResponsibility_IdOrderByCreatedAtDescIdDesc(UUID responsibilityId,Pageable pageable);
}
