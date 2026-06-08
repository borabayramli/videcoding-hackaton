package com.turkcell.jiracli.jira;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class JiraClient {

    private final RestClient restClient;

    public JiraClient(@Value("${jira.base-url}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public JsonNode me(String basicAuth) {
        return restClient.get()
                .uri("/rest/api/2/myself")
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode issue(String basicAuth, String key) {
        return restClient.get()
                .uri("/rest/api/2/issue/{key}", key)
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode search(String basicAuth, String jql, int maxResults) {
        return restClient.get()
                .uri(b -> b.path("/rest/api/2/search")
                        .queryParam("jql", jql)
                        .queryParam("maxResults", maxResults)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode myIssues(String basicAuth, int maxResults) {
        return search(basicAuth, "assignee = currentUser() ORDER BY updated DESC", maxResults);
    }

    public JsonNode userWithGroups(String basicAuth, String username) {
        return restClient.get()
                .uri(b -> b.path("/rest/api/2/user")
                        .queryParam("username", username)
                        .queryParam("expand", "groups")
                        .build())
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode squadOpenIssues(String basicAuth, List<String> groupNames, int maxResults) {
        if (groupNames == null || groupNames.isEmpty()) {
            throw new IllegalArgumentException("groupNames must contain at least one entry");
        }
        String members = groupNames.stream()
                .map(g -> "assignee in membersOf(\""
                        + g.replace("\\", "\\\\").replace("\"", "\\\"")
                        + "\")")
                .collect(Collectors.joining(" OR "));
        // membersOf() bazi Jira kurulumlarinda non-admin kullaniciya bos donebilir;
        // login olan kullanicinin kendi tasklarini garanti gostermek icin assignee = currentUser() ekleniyor.
        String jql = "(" + members + " OR assignee = currentUser())"
                + " AND statusCategory != Done ORDER BY updated DESC";
        return search(basicAuth, jql, maxResults);
    }

    public JsonNode getTransitions(String basicAuth, String key) {
        return restClient.get()
                .uri("/rest/api/2/issue/{key}/transitions", key)
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .retrieve()
                .body(JsonNode.class);
    }

    public void transition(String basicAuth, String key, String transitionId) {
        Map<String, Object> body = Map.of("transition", Map.of("id", transitionId));
        restClient.post()
                .uri("/rest/api/2/issue/{key}/transitions", key)
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    public JsonNode addComment(String basicAuth, String key, String commentBody) {
        Map<String, Object> body = Map.of("body", commentBody);
        return restClient.post()
                .uri("/rest/api/2/issue/{key}/comment", key)
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
    }

    public JsonNode createIssue(String basicAuth,
                                String projectKey,
                                String summary,
                                String description,
                                String issueType) {
        Map<String, Object> fields = new java.util.LinkedHashMap<>();
        fields.put("project", Map.of("key", projectKey));
        fields.put("summary", summary);
        if (description != null && !description.isBlank()) {
            fields.put("description", description);
        }
        fields.put("issuetype", Map.of("name", issueType == null || issueType.isBlank() ? "Task" : issueType));
        Map<String, Object> body = Map.of("fields", fields);

        return restClient.post()
                .uri("/rest/api/2/issue")
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
    }

    public void deleteIssue(String basicAuth, String key) {
        restClient.delete()
                .uri("/rest/api/2/issue/{key}", key)
                .header(HttpHeaders.AUTHORIZATION, basicAuth)
                .retrieve()
                .toBodilessEntity();
    }
}
