package com.turkcell.jiracli.jira;

import com.fasterxml.jackson.databind.JsonNode;
import com.turkcell.jiracli.auth.BearerTokenFilter;
import com.turkcell.jiracli.auth.JiraCredentials;
import com.turkcell.jiracli.jira.dto.CommentRequest;
import com.turkcell.jiracli.jira.dto.CreateIssueRequest;
import com.turkcell.jiracli.jira.dto.SquadAmbiguousResponse;
import com.turkcell.jiracli.jira.dto.TransitionRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/issues")
public class IssueController {

    private final JiraClient jiraClient;
    private final SquadResolver squadResolver;

    public IssueController(JiraClient jiraClient, SquadResolver squadResolver) {
        this.jiraClient = jiraClient;
        this.squadResolver = squadResolver;
    }

    @GetMapping("/me")
    public JsonNode myIssues(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @RequestParam(value = "maxResults", defaultValue = "50") int maxResults) {
        return jiraClient.myIssues(creds.basicAuthHeader(), maxResults);
    }

    @GetMapping("/squad")
    public ResponseEntity<?> squadOpen(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @RequestParam(value = "group", required = false) String group,
            @RequestParam(value = "maxResults", defaultValue = "50") int maxResults) {

        List<String> groups;
        if (group != null && !group.isBlank()) {
            groups = List.of(group);
        } else {
            JsonNode user = jiraClient.userWithGroups(creds.basicAuthHeader(), creds.username());
            groups = squadResolver.candidateGroups(user);
            if (groups.isEmpty()) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(new SquadAmbiguousResponse("no-candidates", groups));
            }
        }
        JsonNode result = jiraClient.squadOpenIssues(creds.basicAuthHeader(), groups, maxResults);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/search")
    public JsonNode search(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @RequestParam("jql") String jql,
            @RequestParam(value = "maxResults", defaultValue = "50") int maxResults) {
        return jiraClient.search(creds.basicAuthHeader(), jql, maxResults);
    }

    @GetMapping("/{key}")
    public JsonNode issue(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @PathVariable String key) {
        return jiraClient.issue(creds.basicAuthHeader(), key);
    }

    @PostMapping
    public ResponseEntity<JsonNode> create(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @Valid @RequestBody CreateIssueRequest request) {
        JsonNode created = jiraClient.createIssue(
                creds.basicAuthHeader(),
                request.projectKey(),
                request.summary(),
                request.description(),
                request.issueType());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{key}")
    public ResponseEntity<Void> delete(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @PathVariable String key) {
        jiraClient.deleteIssue(creds.basicAuthHeader(), key);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{key}/transitions")
    public JsonNode transitions(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @PathVariable String key) {
        return jiraClient.getTransitions(creds.basicAuthHeader(), key);
    }

    @PostMapping("/{key}/transitions")
    public ResponseEntity<Void> applyTransition(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @PathVariable String key,
            @Valid @RequestBody TransitionRequest request) {
        jiraClient.transition(creds.basicAuthHeader(), key, request.transitionId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{key}/comments")
    public ResponseEntity<JsonNode> addComment(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @PathVariable String key,
            @Valid @RequestBody CommentRequest request) {
        JsonNode comment = jiraClient.addComment(creds.basicAuthHeader(), key, request.body());
        return ResponseEntity.status(HttpStatus.CREATED).body(comment);
    }
}
