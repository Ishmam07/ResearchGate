
package com.researchconnect.service.impl;

import com.researchconnect.dto.LoginRequest;
import com.researchconnect.dto.LoginResponse;
import com.researchconnect.entity.User;
import com.researchconnect.exceptions.LoginFlowException;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.LoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class LoginServiceImpl implements LoginService {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private SessionAuthenticationStrategy sessionAuthenticationStrategy;

    @Autowired
    private SecurityContextRepository securityContextRepository;

    @Autowired
    private UserRepository userRepository;

    // ==========================================
    // USERNAME + PASSWORD LOGIN
    // ==========================================

    @Override
    @Transactional
    public LoginResponse login(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {

        String normalizedUsername =
                request.username().trim().toLowerCase(Locale.ROOT);

        // ==========================================
        // 1. AUTHENTICATE CREDENTIALS
        // ==========================================

        final Authentication authentication;

        try {

            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            normalizedUsername,
                            request.password()
                    )
            );

            sessionAuthenticationStrategy.onAuthentication(
                    authentication,
                    httpRequest,
                    httpResponse
            );

        } catch (org.springframework.security.core.AuthenticationException exception) {

            throw LoginFlowException.authenticationFailed(exception);
        }

        // ==========================================
        // 2. VALIDATE AUTHENTICATED PRINCIPAL
        // ==========================================

        if (!(authentication.getPrincipal()
                instanceof ResearchConnectUserDetails principal)) {

            throw new IllegalStateException(
                    "Unexpected authenticated principal."
            );
        }

        // ==========================================
        // 3. UPDATE LAST LOGIN TIMESTAMP
        // ==========================================

        // Lock the ACTIVE user row before updating last-login metadata.
        // Account pseudonymization takes the same users-row lock, preventing
        // a login racing with deletion from restoring last_login_at.
        User user = userRepository.findByIdAndAccountStatusForUpdate(
                        principal.getUserId(),
                        com.researchconnect.enums.AccountStatus.ACTIVE
                )
                .orElseThrow(
                        () -> LoginFlowException.authenticationFailed(null)
                );

        // Credentials may change after AuthenticationManager loads the
        // principal. Reject a stale principal if the version has advanced.
        if (user.getCredentialVersion() != principal.getCredentialVersion()) {
            throw LoginFlowException.authenticationFailed(null);
        }

        user.setLastLoginAt(Instant.now());

        userRepository.save(user);

        // ==========================================
        // 4. BUILD SECURITY CONTEXT
        // ==========================================

        SecurityContext securityContext =
                SecurityContextHolder.createEmptyContext();

        securityContext.setAuthentication(authentication);

        SecurityContextHolder.setContext(securityContext);

        securityContextRepository.saveContext(
                securityContext,
                httpRequest,
                httpResponse
        );

        // ==========================================
        // 5. EXTRACT APPLICATION ROLES ONLY
        // ==========================================

        List<String> roles = authentication.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority ->
                        authority != null
                                && authority.startsWith("ROLE_")
                )
                .map(authority -> authority.substring(5))
                .toList();

        if (roles.isEmpty()) {
            throw new IllegalStateException(
                    "Authenticated account has no application roles."
            );
        }

        // ==========================================
        // 6. RETURN LOGIN RESPONSE
        // ==========================================

        return new LoginResponse(
                "Login successful.",
                principal.getUserId(),
                principal.getUsername(),
                roles
        );
    }
}
