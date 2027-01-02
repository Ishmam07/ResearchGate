package com.researchconnect.configs;

import com.researchconnect.repository.UserRepository;
import com.researchconnect.security.CredentialVersionValidationFilter;
import com.researchconnect.security.ResearchConnectUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import jakarta.servlet.DispatcherType;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(
            CsrfTokenRepository csrfTokenRepository
    ) {

        return new CompositeSessionAuthenticationStrategy(
                List.of(
                        new ChangeSessionIdAuthenticationStrategy(),
                        new CsrfAuthenticationStrategy(csrfTokenRepository)
                )
        );
    }

    @Bean
    public AuthenticationProvider authenticationProvider(
            ResearchConnectUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationProvider authenticationProvider
    ) {

        return new ProviderManager(authenticationProvider);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AuthenticationProvider authenticationProvider,
            CsrfTokenRepository csrfTokenRepository,
            SecurityContextRepository securityContextRepository,
            UserRepository userRepository
    ) throws Exception {

        CredentialVersionValidationFilter credentialVersionFilter =
                new CredentialVersionValidationFilter(userRepository);

        http
                .authenticationProvider(authenticationProvider)

                .securityContext(securityContext -> securityContext
                        .securityContextRepository(
                                securityContextRepository
                        )
                )

                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(
                                new XorCsrfTokenRequestAttributeHandler()
                        )
                )

                .authorizeHttpRequests(authorize -> authorize

                        // Allow internal servlet error dispatches.
                        // Normal requests still follow the rules below.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/auth/csrf"
                        ).permitAll()

                        .requestMatchers(
                                "/api/v1/auth/signup/otp/request",
                                "/api/v1/auth/signup/otp/verify"
                        ).permitAll()

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/signup/complete",
                                "/api/v1/auth/login"
                        ).permitAll()

                        // Public password-reset endpoints.

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/password-reset/otp/request",
                                "/api/v1/auth/password-reset/otp/verify",
                                "/api/v1/auth/password-reset/complete"
                        ).permitAll()

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/logout"
                        ).authenticated()

                        // Every Admin endpoint requires ROLE_ADMIN.

                        .requestMatchers(
                                "/api/v1/admin/**"
                        ).hasRole("ADMIN")

                        // WebSocket handshakes require the existing authenticated HTTP session.
                        // STOMP destinations are independently restricted by the inbound channel interceptor.
                        .requestMatchers("/ws", "/ws/**").authenticated()

                        // All researcher profile endpoints require authentication.

                        .requestMatchers(
                                "/api/v1/profiles/me",
                                "/api/v1/profiles/me/**"
                        ).authenticated()

                        // Researcher discovery requires authentication.

                        .requestMatchers(
                                "/api/v1/researchers",
                                "/api/v1/researchers/**"
                        ).authenticated()

                        // Research opportunity management is restricted
                        // to authenticated Student and Faculty accounts.
                        .requestMatchers(
                                "/api/v1/opportunities",
                                "/api/v1/opportunities/**"
                        ).hasAnyRole("STUDENT", "FACULTY")

                                // Research project workspace is restricted
                                // to authenticated Student and Faculty accounts.
                                .requestMatchers(
                                        "/api/v1/research-projects",
                                        "/api/v1/research-projects/**"
                                ).hasAnyRole("STUDENT", "FACULTY")

                        // Private Project invitations and team membership.
                        .requestMatchers(
                                "/api/v1/project-invitations/**"
                        ).hasAnyRole("STUDENT", "FACULTY")

            // Saved items are restricted to Student and Faculty accounts.
            .requestMatchers(
                    "/api/v1/saved-items",
                    "/api/v1/saved-items/**"
            ).hasAnyRole("STUDENT", "FACULTY")

                        // Applicant-owned application history and withdrawal.
                        .requestMatchers(
                                "/api/v1/opportunity-applications/**"
                        ).hasAnyRole("STUDENT", "FACULTY")

                        // Incoming and outgoing collaboration invitations.
                        .requestMatchers(
                                "/api/v1/opportunity-invitations/**"
                        ).hasAnyRole("STUDENT", "FACULTY")

                        // Direct messaging is restricted to Student/Faculty accounts.
                        .requestMatchers(
                                "/api/v1/messages/**"
                        ).hasAnyRole("STUDENT", "FACULTY")

                        // Authenticated accounts (including Admin) may read only their own inbox.
                        .requestMatchers(
                                "/api/v1/notifications",
                                "/api/v1/notifications/**"
                        ).authenticated()

                        // Each signed-in account manages only its own settings.
                        .requestMatchers("/api/v1/account/**").authenticated()

                        // Deny every endpoint not explicitly permitted.

                        .anyRequest().denyAll()
                )

                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)

                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.IF_REQUIRED
                        )
                )

                // Validate credential version after SecurityContext loading.

                .addFilterAfter(
                        credentialVersionFilter,
                        SecurityContextHolderFilter.class
                );

        return http.build();
    }
}
