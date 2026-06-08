package com.turkcell.jiracli.auth;

import java.time.Instant;

public record JiraCredentials(String username, String basicAuthHeader, Instant expiresAt) {

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
