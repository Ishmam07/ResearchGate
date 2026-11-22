
package com.researchconnect.service.impl;

import com.researchconnect.service.LogoutService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

@Service
public class LogoutServiceImpl implements LogoutService {

    @Autowired
    private SecurityContextRepository securityContextRepository;

    // ==========================================
    // LOGOUT CURRENT USER
    // ==========================================

    @Override
    public void logout(
            HttpServletRequest request,
            HttpServletResponse response
    ) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        SecurityContextLogoutHandler logoutHandler =
                new SecurityContextLogoutHandler();

        logoutHandler.setSecurityContextRepository(
                securityContextRepository
        );

        logoutHandler.setInvalidateHttpSession(true);
        logoutHandler.setClearAuthentication(true);

        logoutHandler.logout(
                request,
                response,
                authentication
        );
    }
}
