package com.turkcell.jiracli.agile.review;

import com.fasterxml.jackson.databind.JsonNode;
import com.turkcell.jiracli.agile.ai.FallbackManager;
import com.turkcell.jiracli.agile.ai.JsonParser;
import com.turkcell.jiracli.agile.ai.LlmService;
import com.turkcell.jiracli.agile.ai.PromptBuilder;
import com.turkcell.jiracli.agile.ai.ResponseValidator;
import com.turkcell.jiracli.agile.decomposition.SkillMatrixProvider;
import com.turkcell.jiracli.agile.review.dto.ExecutiveSummary;
import com.turkcell.jiracli.agile.review.dto.SprintHealth;
import com.turkcell.jiracli.agile.review.dto.SprintReviewResult;
import com.turkcell.jiracli.agile.review.dto.SprintSummary;
import com.turkcell.jiracli.auth.JiraCredentials;
import com.turkcell.jiracli.jira.JiraClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Locale;

/**
 * EPIC-3: Sprint review flow (analiz §28).
 *   Sprint data → Metrics → Health Score → LLM prompt → Executive summary.
 *
 * Sprint identifier is passed as the JQL value (e.g. "Sprint-23" or a numeric
 * Jira Software sprint id). For hackathon we use plain JQL `sprint = "..."`.
 */
@Service
public class SprintReviewService {

    private static final Logger log = LoggerFactory.getLogger(SprintReviewService.class);

    private final JiraClient jiraClient;
    private final LlmService llm;
    private final PromptBuilder prompts;
    private final JsonParser parser;
    private final ResponseValidator validator;
    private final FallbackManager fallback;
    private final HealthScoreCalculator healthCalc;
    private final SkillMatrixProvider skillMatrix;

    private final String storyPointField;
    private final int maxResults;

    public SprintReviewService(JiraClient jiraClient, LlmService llm, PromptBuilder prompts,
                               JsonParser parser, ResponseValidator validator, FallbackManager fallback,
                               HealthScoreCalculator healthCalc, SkillMatrixProvider skillMatrix,
                               @Value("${agile.story-point-field}") String storyPointField,
                               @Value("${agile.max-results:100}") int maxResults) {
        this.jiraClient = jiraClient;
        this.llm = llm;
        this.prompts = prompts;
        this.parser = parser;
        this.validator = validator;
        this.fallback = fallback;
        this.healthCalc = healthCalc;
        this.skillMatrix = skillMatrix;
        this.storyPointField = storyPointField;
        this.maxResults = maxResults;
    }

    public SprintReviewResult review(String sprintId, JiraCredentials creds) {
        SprintSummary summary = computeSummary(sprintId, creds);
        SprintHealth health = healthCalc.compute(summary, skillMatrix.team());
        ExecutiveSummary executive = executive(sprintId, summary, health);
        return new SprintReviewResult(sprintId, summary, health, executive);
    }

    public SprintSummary computeSummary(String sprintId, JiraCredentials creds) {
        String jql = "sprint = \"" + sprintId.replace("\"", "\\\"") + "\"";
        try {
            JsonNode result = jiraClient.search(creds.basicAuthHeader(), jql, maxResults);
            int plannedSp = 0;
            int completedSp = 0;
            int blockedCount = 0;
            for (JsonNode issue : result.path("issues")) {
                JsonNode fields = issue.path("fields");
                double sp = fields.path(storyPointField).isNumber()
                        ? fields.path(storyPointField).asDouble() : 0.0;
                plannedSp += (int) Math.round(sp);
                String statusCategory = fields.path("status").path("statusCategory").path("key").asText("");
                if ("done".equalsIgnoreCase(statusCategory)) {
                    completedSp += (int) Math.round(sp);
                }
                if (isBlocked(fields)) blockedCount++;
            }
            int carryOverSp = Math.max(0, plannedSp - completedSp);
            double completionRate = plannedSp == 0 ? 0.0 : ((double) completedSp) / plannedSp;
            return new SprintSummary(plannedSp, completedSp, carryOverSp, blockedCount, completionRate);
        } catch (Exception e) {
            log.warn("Sprint summary failed for {}: {}", sprintId, e.getMessage());
            return new SprintSummary(0, 0, 0, 0, 0.0);
        }
    }

    private boolean isBlocked(JsonNode fields) {
        String statusName = fields.path("status").path("name").asText("").toLowerCase(Locale.ROOT);
        if (statusName.contains("block")) return true;
        // Some Jira tenants flag via the "Flagged" custom field; treat any non-null array there as blocked.
        JsonNode flagged = fields.path("customfield_10021");        // tenant default for "Flagged"
        return flagged.isArray() && flagged.size() > 0;
    }

    private ExecutiveSummary executive(String sprintId, SprintSummary summary, SprintHealth health) {
        try {
            String prompt = prompts.buildSprintReview(sprintId, summary, health);
            String raw = llm.complete(prompt);
            JsonNode parsed = parser.parse(raw);
            if (!validator.isValidExecutiveSummary(parsed)) {
                log.warn("Executive summary JSON invalid (provider={}); using fallback", llm.providerName());
                return fallback.executiveSummaryFallback(summary.completedSp(), summary.plannedSp(), health.healthScore());
            }
            return new ExecutiveSummary(
                    parsed.get("summaryTitle").asText(),
                    parsed.get("whatWeAchieved").asText(),
                    collect(parsed.get("risks")),
                    collect(parsed.get("recommendations")));
        } catch (Exception e) {
            log.warn("Executive summary failed: {}", e.getMessage());
            return fallback.executiveSummaryFallback(summary.completedSp(), summary.plannedSp(), health.healthScore());
        }
    }

    private static java.util.List<String> collect(JsonNode arr) {
        java.util.List<String> out = new ArrayList<>();
        if (arr != null && arr.isArray()) arr.forEach(n -> out.add(n.asText()));
        return out;
    }
}
