
package com.researchconnect.repository;

import com.researchconnect.entity.Affiliation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AffiliationRepository
        extends JpaRepository<Affiliation, UUID> {

    List<Affiliation> findAllByUser_IdOrderByCreatedAtDesc(UUID userId);
}
