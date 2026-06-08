package com.turkcell.jiracli.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
public class BearerTokenFilter extends OncePerRequestFilter {

    public static final String CREDENTIALS_ATTRIBUTE = "jiraCredentials";

    private final TokenStore tokenStore;

    public BearerTokenFilter(TokenStore tokenStore) {
        this.tokenStore = tokenStore;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = header.substring(7).trim();
            Optional<JiraCredentials> creds = tokenStore.lookup(token);
            if (creds.isPresent()) {
                JiraCredentials c = creds.get();
                request.setAttribute(CREDENTIALS_ATTRIBUTE, c);
                AbstractAuthenticationToken auth = new BearerAuthentication(token, c);
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        chain.doFilter(request, response);
    }

    static final class BearerAuthentication extends AbstractAuthenticationToken {
        private final String token;
        private final JiraCredentials credentials;

        BearerAuthentication(String token, JiraCredentials credentials) {
            super(List.of(new SimpleGrantedAuthority("ROLE_USER")));
            this.token = token;
            this.credentials = credentials;
            setAuthenticated(true);
        }

        @Override public Object getCredentials() { return token; }
        @Override public Object getPrincipal() { return credentials.username(); }
        public JiraCredentials jiraCredentials() { return credentials; }
    }
}
