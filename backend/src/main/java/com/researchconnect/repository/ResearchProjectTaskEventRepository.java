package com.researchconnect.repository;
import com.researchconnect.entity.ResearchProjectTaskEvent;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ResearchProjectTaskEventRepository extends JpaRepository<ResearchProjectTaskEvent,UUID> {
 Page<ResearchProjectTaskEvent> findAllByTask_IdOrderByCreatedAtDescIdDesc(UUID taskId,Pageable pageable);
}
