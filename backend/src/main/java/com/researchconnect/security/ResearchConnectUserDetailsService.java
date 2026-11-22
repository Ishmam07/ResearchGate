package com.researchconnect.security;

import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ResearchConnectUserDetailsService
        implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        if (username == null || username.isBlank()) {
            throw new UsernameNotFoundException(
                    "Invalid username or password."
            );
        }

        User user = userRepository
                .findByUsernameIgnoreCase(username.trim())
                .orElseThrow(
                        () -> new UsernameNotFoundException(
                                "Invalid username or password."
                        )
                );

        // Load database roles and convert them
        // into Spring Security authorities.

        List<SimpleGrantedAuthority> authorities =
                userRoleRepository
                        .findAllByUser_Id(user.getId())
                        .stream()
                        .map(UserRole::getRole)
                        .map(Role::getCode)
                        .map(roleCode ->
                                new SimpleGrantedAuthority(
                                        "ROLE_" + roleCode
                                )
                        )
                        .toList();

        // Fail closed if the account has no assigned role.

        if (authorities.isEmpty()) {
            throw new UsernameNotFoundException(
                    "Invalid username or password."
            );
        }

        AccountStatus status = user.getAccountStatus();

        boolean enabled = status == AccountStatus.ACTIVE;

        boolean accountNonLocked =
                status != AccountStatus.SUSPENDED;

        return new ResearchConnectUserDetails(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getCredentialVersion(),
                authorities,
                enabled,
                accountNonLocked
        );
    }
}