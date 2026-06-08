package com.turkcell.jiracli.agile.planning;

import com.fasterxml.jackson.databind.JsonNode;
import com.turkcell.jiracli.agile.ai.FallbackManager;
import com.turkcell.jiracli.agile.ai.JsonParser;
import com.turkcell.jiracli.agile.ai.LlmService;
import com.turkcell.jiracli.agile.ai.PromptBuilder;
import com.turkcell.jiracli.agile.ai.ResponseValidator;
import com.turkcell.jiracli.agile.planning.dto.SizingEstimate;
import com.turkcell.jiracli.agile.velocity.VelocityService;
import com.turkcell.jiracli.auth.JiraCredentials;
import com.turkcell.jiracli.jira.JiraClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * EPIC-1: Predictive Sizing flow (analiz §11).
 *   User selects issue → backend reads issue → loads similar Done issues
 *   → calculates velocity → builds prompt → LLM → JSON → validate → return.
 */
@Service
public class PredictivePlanningService {

    private static final Logger log = LoggerFactory.getLogger(PredictivePlanningService.class);

    private final JiraClient jiraClient;
    private final LlmService llm;
    private final PromptBuilder prompts;
    private final JsonParser parser;
    private final ResponseValidator validator;
    private final FallbackManager fallback;
    private final VelocityService velocityService;
    private final int similarLimit;

    public PredictivePlanningService(
            JiraClient jiraClient,
            LlmService llm,
            PromptBuilder prompts,
            JsonParser parser,
            ResponseValidator validator,
            FallbackManager fallback,
            VelocityService velocityService,
            @Value("${llm.similar-issues-limit:5}") int similarLimit) {
        this.jiraClient = jiraClient;
        this.llm = llm;
        this.prompts = prompts;
        this.parser = parser;
        this.validator = validator;
        this.fallback = fallback;
        this.velocityService = velocityService;
        this.similarLimit = similarLimit;
    }

    public SizingEstimate estimate(String issueKey, JiraCredentials creds) {
        double velocityAvg = velocityService.average(creds);
        try {
            JsonNode issue = jiraClient.issue(creds.basicAuthHeader(), issueKey);
            List<JsonNode> similar = findSimilarDoneIssues(creds, projectOf(issueKey), issueKey);
            String prompt = prompts.buildSizing(issue, similar, velocityAvg);
            String raw = llm.complete(prompt);
            JsonNode parsed = parser.parse(raw);
            if (!validator.isValidSizing(parsed)) {
                log.warn("Sizing JSON shape invalid for {} (provider={}); using fallback",
                        issueKey, llm.providerName());
                return fallback.sizingFallback(velocityAvg);
            }
            return new SizingEstimate(
                    parsed.get("predictedStoryPoint").asInt(),
                    parsed.get("confidenceScore").asInt(),
                    parsed.get("riskLevel").asText(),
                    parsed.get("reasoning").asText());
        } catch (Exception e) {
            log.warn("Sizing failed for {}: {} — falling back", issueKey, e.getMessage());
            return fallback.sizingFallback(velocityAvg);
        }
    }

    private List<JsonNode> findSimilarDoneIssues(JiraCredentials creds, String projectKey, String excludeKey) {
        String jql = "project = " + projectKey
                + " AND statusCategory = Done"
                + " AND key != " + excludeKey
                + " ORDER BY resolved DESC";
        try {
            JsonNode result = jiraClient.search(creds.basicAuthHeader(), jql, similarLimit);
            List<JsonNode> list = new ArrayList<>();
            result.path("issues").forEach(list::add);
            return list;
        } catch (Exception e) {
            log.debug("Similar-issue search failed: {}", e.getMessage());
            return List.of();
        }
    }

    private static String projectOf(String issueKey) {
        int dash = issueKey.indexOf('-');
        return dash > 0 ? issueKey.substring(0, dash) : issueKey;
    }
}
