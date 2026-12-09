package com.researchconnect.repository;
import com.researchconnect.entity.ResearchProjectAgreementAcknowledgementEvent;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ResearchProjectAgreementAcknowledgementEventRepository extends JpaRepository<ResearchProjectAgreementAcknowledgementEvent,UUID> {
 Page<ResearchProjectAgreementAcknowledgementEvent> findAllByAgreement_IdOrderByCreatedAtDescIdDesc(UUID agreementId,Pageable pageable);
}
