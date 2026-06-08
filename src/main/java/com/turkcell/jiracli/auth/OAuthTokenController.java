package com.turkcell.jiracli.auth;

import com.turkcell.jiracli.jira.JiraClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@RestController
@RequestMapping("/oauth")
public class OAuthTokenController {

    private static final Logger log = LoggerFactory.getLogger(OAuthTokenController.class);

    private final TokenStore tokenStore;
    private final JiraClient jiraClient;

    public OAuthTokenController(TokenStore tokenStore, JiraClient jiraClient) {
        this.tokenStore = tokenStore;
        this.jiraClient = jiraClient;
    }

    @PostMapping(
            value = "/token",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> token(
            @RequestParam("grant_type") String grantType,
            @RequestParam(value = "username", required = false) String username,
            @RequestParam(value = "password", required = false) String password) {

        if (!"password".equals(grantType)) {
            return errorResponse(HttpStatus.BAD_REQUEST, "unsupported_grant_type",
                    "Only grant_type=password is supported.");
        }
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return errorResponse(HttpStatus.BAD_REQUEST, "invalid_request",
                    "username and password are required.");
        }

        String basicAuth = "Basic " + Base64.getEncoder().encodeToString(
                (username + ":" + password).getBytes(StandardCharsets.UTF_8));

        try {
            jiraClient.me(basicAuth);
        } catch (HttpClientErrorException.Unauthorized e) {
            log.info("Jira rejected credentials for user={}", username);
            return errorResponse(HttpStatus.UNAUTHORIZED, "invalid_grant",
                    "Invalid username or password.");
        } catch (HttpClientErrorException.Forbidden e) {
            return errorResponse(HttpStatus.FORBIDDEN, "invalid_grant",
                    "Jira denied access for this account.");
        } catch (RestClientException e) {
            log.warn("Jira unreachable during login: {}", e.getMessage());
            return errorResponse(HttpStatus.BAD_GATEWAY, "server_error",
                    "Jira upstream error: " + e.getMessage());
        }

        String token = tokenStore.issue(username, password);
        TokenResponse body = TokenResponse.bearer(token, tokenStore.ttlSeconds(), username);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("Pragma", "no-cache")
                .body(body);
    }

    @PostMapping(value = "/revoke", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Void> revoke(@RequestParam("token") String token) {
        tokenStore.revoke(token);
        return ResponseEntity.ok().build();
    }

    private ResponseEntity<OAuthErrorResponse> errorResponse(HttpStatus status, String error, String description) {
        return ResponseEntity.status(status).body(new OAuthErrorResponse(error, description));
    }
}
