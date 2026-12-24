package com.finora.common.security;

import com.finora.user.UserRole;

import java.util.UUID;

public record AuthenticatedUser(UUID id, String email, UserRole role) {
    public AuthenticatedUser(UUID id, String email) {
        this(id, email, UserRole.USER);
    }
}
