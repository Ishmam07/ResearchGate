package com.researchconnect.service.impl;

import com.researchconnect.enums.AccountStatus;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.ResearcherEndpointAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class ResearcherEndpointAccessServiceImpl implements ResearcherEndpointAccessService {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    public ResearcherEndpointAccessServiceImpl(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
    }

    @Override
    public void requireActiveResearcher(UUID userId, boolean lockAccount) {
        boolean active = lockAccount
                ? userRepository.findByIdAndAccountStatusForUpdate(userId, AccountStatus.ACTIVE).isPresent()
                : userRepository.findByIdAndAccountStatus(userId, AccountStatus.ACTIVE).isPresent();
        if (!active) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "An active researcher account is required.");
        }
        if (userRoleRepository.existsByUser_IdAndRole_Code(userId, "ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator accounts cannot use researcher endpoints.");
        }
        boolean researcher = userRoleRepository.existsByUser_IdAndRole_Code(userId, "STUDENT")
                || userRoleRepository.existsByUser_IdAndRole_Code(userId, "FACULTY");
        if (!researcher) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Student and Faculty accounts can use this endpoint.");
        }
    }
}
