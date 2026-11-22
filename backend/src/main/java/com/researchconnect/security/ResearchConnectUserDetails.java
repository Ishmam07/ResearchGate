package com.researchconnect.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class ResearchConnectUserDetails implements UserDetails {

    private final UUID userId;

    private final String username;

    private final String password;

    private final long credentialVersion;

    private final Collection<? extends GrantedAuthority> authorities;

    private final boolean enabled;

    private final boolean accountNonLocked;

    public ResearchConnectUserDetails(
            UUID userId,
            String username,
            String password,
            long credentialVersion,
            Collection<? extends GrantedAuthority> authorities,
            boolean enabled,
            boolean accountNonLocked
    ) {

        this.userId = userId;
        this.username = username;
        this.password = password;
        this.credentialVersion = credentialVersion;

        this.authorities = Collections.unmodifiableList(
                List.copyOf(authorities)
        );

        this.enabled = enabled;
        this.accountNonLocked = accountNonLocked;
    }

    public UUID getUserId() {
        return userId;
    }

    public long getCredentialVersion() {
        return credentialVersion;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}