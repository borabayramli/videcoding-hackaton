package com.turkcell.jiracli.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenStore {

    private static final Logger log = LoggerFactory.getLogger(TokenStore.class);

    private final ConcurrentHashMap<String, JiraCredentials> store = new ConcurrentHashMap<>();
    private final long ttlSeconds;

    public TokenStore(@Value("${auth.token-ttl-seconds:3600}") long ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
    }

    public String issue(String username, String password) {
        String basic = "Basic " + Base64.getEncoder().encodeToString(
                (username + ":" + password).getBytes(StandardCharsets.UTF_8));
        String token = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plusSeconds(ttlSeconds);
        store.put(token, new JiraCredentials(username, basic, expiresAt));
        log.debug("Issued token for user={} expiresAt={}", username, expiresAt);
        return token;
    }

    public Optional<JiraCredentials> lookup(String token) {
        if (token == null) return Optional.empty();
        JiraCredentials c = store.get(token);
        if (c == null) return Optional.empty();
        if (c.isExpired()) {
            store.remove(token);
            return Optional.empty();
        }
        return Optional.of(c);
    }

    public void revoke(String token) {
        if (token != null) store.remove(token);
    }

    public long ttlSeconds() {
        return ttlSeconds;
    }

    @Scheduled(fixedDelayString = "${auth.cleanup-interval-seconds:300}000")
    void cleanupExpired() {
        int removed = 0;
        for (var entry : store.entrySet()) {
            if (entry.getValue().isExpired()) {
                store.remove(entry.getKey());
                removed++;
            }
        }
        if (removed > 0) log.debug("Evicted {} expired tokens", removed);
    }
}
