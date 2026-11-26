package com.researchconnect.service;

import java.util.UUID;

public interface AdminAuthorizationService {

    void requireActiveAdmin(UUID authenticatedUserId);
}