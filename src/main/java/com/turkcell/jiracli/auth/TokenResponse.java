package com.turkcell.jiracli.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn,
        @JsonProperty("username") String username
) {
    public static TokenResponse bearer(String token, long expiresIn, String username) {
        return new TokenResponse(token, "Bearer", expiresIn, username);
    }
}
