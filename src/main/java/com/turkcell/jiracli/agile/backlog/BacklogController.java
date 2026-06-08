package com.turkcell.jiracli.agile.backlog;

import com.fasterxml.jackson.databind.JsonNode;
import com.turkcell.jiracli.auth.BearerTokenFilter;
import com.turkcell.jiracli.auth.JiraCredentials;
import com.turkcell.jiracli.jira.JiraClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Convenience wrapper around {@code /api/issues/search} that uses the configured
 * squad/backlog JQL from {@code agile.backlog-jql}. Lets the React UI fetch
 * "my squad's open work" without composing the JQL itself.
 *
 *  GET /api/agile/backlog?maxResults=50
 *  GET /api/agile/backlog?jql=<override>&maxResults=50
 */
@RestController
public class BacklogController {

    private final JiraClient jiraClient;
    private final String defaultBacklogJql;
    private final int defaultMaxResults;

    public BacklogController(
            JiraClient jiraClient,
            @Value("${agile.backlog-jql}") String defaultBacklogJql,
            @Value("${agile.max-results:50}") int defaultMaxResults) {
        this.jiraClient = jiraClient;
        this.defaultBacklogJql = defaultBacklogJql;
        this.defaultMaxResults = defaultMaxResults;
    }

    @GetMapping("/api/agile/backlog")
    public JsonNode backlog(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @RequestParam(value = "jql", required = false) String jql,
            @RequestParam(value = "maxResults", required = false) Integer maxResults) {
        String effectiveJql = (jql == null || jql.isBlank()) ? defaultBacklogJql : jql;
        int max = maxResults == null ? defaultMaxResults : maxResults;
        return jiraClient.search(creds.basicAuthHeader(), effectiveJql, max);
    }
}
