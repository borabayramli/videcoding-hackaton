package com.turkcell.jiracli.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OAuthErrorResponse(
        @JsonProperty("error") String error,
        @JsonProperty("error_description") String errorDescription
) {
}
