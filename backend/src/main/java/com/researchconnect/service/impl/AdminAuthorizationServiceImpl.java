package com.researchconnect.service.impl;

import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.AdminAuthorizationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class AdminAuthorizationServiceImpl
        implements AdminAuthorizationService {

    private static final String ADMIN_ROLE = "ADMIN";

    private final UserRepository userRepository;

    private final UserRoleRepository userRoleRepository;

    public AdminAuthorizationServiceImpl(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
    }

    // ==========================================
    // VERIFY CURRENT ADMIN AUTHORIZATION
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public void requireActiveAdmin(UUID authenticatedUserId) {

        if (authenticatedUserId == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required."
            );
        }

        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.FORBIDDEN,
                                "Administrator access is not permitted."
                        )
                );

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "An active account is required for Admin operations."
            );
        }

        boolean stillHasAdminRole =
                userRoleRepository.existsByUser_IdAndRole_Code(
                        authenticatedUserId,
                        ADMIN_ROLE
                );

        if (!stillHasAdminRole) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Administrator access is not permitted."
            );
        }
    }
}