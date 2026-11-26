package com.researchconnect.repository;

import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface UserRoleRepository
        extends JpaRepository<UserRole, UserRoleId> {

    List<UserRole> findAllByUser_Id(UUID userId);

    boolean existsByUser_IdAndRole_Code(
            UUID userId,
            String roleCode
    );
}