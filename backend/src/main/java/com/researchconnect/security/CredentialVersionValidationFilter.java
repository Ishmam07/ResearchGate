package com.researchconnect.security;

import com.researchconnect.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

public class CredentialVersionValidationFilter
        extends OncePerRequestFilter {

    private final UserRepository userRepository;

    public CredentialVersionValidationFilter(
            UserRepository userRepository
    ) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        // No authenticated ResearchConnect principal:
        // continue with the normal security flow.

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal()
                instanceof ResearchConnectUserDetails principal)) {

            filterChain.doFilter(request, response);
            return;
        }

        final Optional<Long> currentVersion;

        try {

            currentVersion =
                    userRepository.findCredentialVersionById(
                            principal.getUserId()
                    );

        } catch (DataAccessException exception) {

            // Fail closed when credential validation
            // cannot be completed because of a database failure.

            SecurityContextHolder.clearContext();

            response.sendError(
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Authentication validation is temporarily unavailable."
            );

            return;
        }

        // Missing account or credential version mismatch
        // means this authenticated session is no longer valid.

        if (currentVersion.isEmpty()
                || currentVersion.get()
                != principal.getCredentialVersion()) {

            invalidateSession(request);

            SecurityContextHolder.clearContext();

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Your session is no longer valid. Please log in again."
            );

            return;
        }

        filterChain.doFilter(request, response);
    }

    // ==========================================
    // INVALIDATE CURRENT SESSION
    // ==========================================

    private void invalidateSession(
            HttpServletRequest request
    ) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return;
        }

        try {

            session.invalidate();

        } catch (IllegalStateException ignored) {

            // Session was already invalidated.
        }
    }
}