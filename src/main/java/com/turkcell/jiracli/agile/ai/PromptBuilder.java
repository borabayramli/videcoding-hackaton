package com.turkcell.jiracli.agile.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.turkcell.jiracli.agile.decomposition.dto.DecomposedTask;
import com.turkcell.jiracli.agile.decomposition.dto.Developer;
import com.turkcell.jiracli.agile.review.dto.SprintHealth;
import com.turkcell.jiracli.agile.review.dto.SprintSummary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds prompts following analiz §30 LLM Communication Standard:
 *  ROLE / CONTEXT / INPUT / RULES / OUTPUT SCHEMA.
 *
 * All prompts include "Return JSON only" so OpenAI's json_object response mode
 * (response_format=json_object) is honored.
 */
@Component
public class PromptBuilder {

    private static final String SECTION = "\n\n";

    private final ObjectMapper mapper;
    private final String storyPointField;

    public PromptBuilder(ObjectMapper mapper,
                         @Value("${agile.story-point-field}") String storyPointField) {
        this.mapper = mapper;
        this.storyPointField = storyPointField;
    }

    // ---------- EPIC-1 ----------

    public String buildSizing(JsonNode issue, List<JsonNode> similar, double velocityAvg) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("issue", trimIssue(issue));
        input.put("teamVelocityAvg", velocityAvg);
        input.put("historicalSimilarIssues", similar == null ? List.of() : similar.stream().map(this::trimIssue).toList());
        return prompt(
                "You are an experienced Scrum Master estimating story points (Fibonacci 1,2,3,5,8,13).",
                "We are estimating story points for a Jira issue using historical performance data.",
                input,
                List.of(
                        "Use ONLY Fibonacci values: 1, 2, 3, 5, 8, 13.",
                        "confidenceScore is an integer 0-100.",
                        "riskLevel must be exactly Low, Medium, or High.",
                        "Do NOT invent data not present in the input.",
                        "Return JSON only, no prose."),
                "{ \"predictedStoryPoint\": int, \"confidenceScore\": int, \"riskLevel\": \"Low|Medium|High\", \"reasoning\": \"1-2 sentences\" }");
    }

    public String buildBlocker(JsonNode issue, List<String> recentComments) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("issue", trimIssue(issue));
        input.put("recentComments", recentComments == null ? List.of() : recentComments);
        return prompt(
                "You are an Agile Coach analyzing blocked work and proposing concrete next steps.",
                "A Jira issue appears blocked; identify the root cause and suggest unblocking actions.",
                input,
                List.of(
                        "rootCause is a short factual statement, not a guess.",
                        "riskLevel must be exactly Low, Medium, or High.",
                        "recommendations is an array of EXACTLY 3 short, concrete next steps.",
                        "Do NOT invent data not present in the input.",
                        "Return JSON only."),
                "{ \"rootCause\": \"...\", \"riskLevel\": \"Low|Medium|High\", \"recommendations\": [\"...\",\"...\",\"...\"] }");
    }

    // ---------- EPIC-2 ----------

    public String buildDecomposition(JsonNode story) {
        Map<String, Object> input = Map.of("story", trimIssue(story));
        return prompt(
                "You are a senior tech lead who decomposes business stories into implementation-ready technical subtasks.",
                "Decompose the given Jira story into 3-7 concrete technical subtasks.",
                input,
                List.of(
                        "Allowed task types: Frontend, Backend, Database, Integration, Testing, DevOps, Documentation.",
                        "estimateHours must be between 0.5 and 16.",
                        "dependencies references other task titles in the same list (or [] if none).",
                        "title is 3-8 words. description is one sentence.",
                        "Return JSON only."),
                "{ \"storyKey\": \"...\", \"tasks\": [ { \"type\": \"...\", \"title\": \"...\", \"description\": \"...\", \"estimateHours\": number, \"dependencies\": [\"...\"] } ] }");
    }

    public String buildAssignment(List<DecomposedTask> tasks, List<Developer> team, List<Map<String, Object>> scoredCandidates) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("tasks", tasks);
        input.put("team", team);
        input.put("deterministicScores", scoredCandidates);
        return prompt(
                "You are a Team Lead allocating work to developers using a deterministic skill+capacity score.",
                "Pick the best owner and one alternative for each task. The backend has pre-computed top candidates and their scores; honor those rankings.",
                input,
                List.of(
                        "Use the provided deterministicScores ranking: pick the highest as owner, the second as alternative.",
                        "reason is one sentence citing skill match and current load.",
                        "Do NOT invent developer names. Use only names in the team list.",
                        "Return JSON only."),
                "{ \"assignments\": [ { \"task\": \"...\", \"owner\": \"...\", \"alternative\": \"...\", \"reason\": \"...\" } ] }");
    }

    // ---------- EPIC-3 ----------

    public String buildSprintReview(String sprintName, SprintSummary summary, SprintHealth health) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("sprintName", sprintName);
        input.put("summary", summary);
        input.put("health", health);
        return prompt(
                "You are an Engineering Manager preparing an executive sprint summary.",
                "Summarize a completed sprint for senior leadership. Output narrative + concrete risks and recommendations.",
                input,
                List.of(
                        "summaryTitle: max 10 words, single line.",
                        "whatWeAchieved: 2-3 sentences covering delivery + key wins.",
                        "risks: 2-3 short bullets focused on what threatens next sprint.",
                        "recommendations: 2-3 actionable next steps tied to the risks.",
                        "Do NOT fabricate metrics outside the provided input.",
                        "Return JSON only."),
                "{ \"summaryTitle\": \"...\", \"whatWeAchieved\": \"...\", \"risks\": [\"...\"], \"recommendations\": [\"...\"] }");
    }

    // ---------- Internals ----------

    private String prompt(String role, String context, Map<String, Object> input,
                          List<String> rules, String outputSchema) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("ROLE\n").append(role).append(SECTION);
        sb.append("CONTEXT\n").append(context).append(SECTION);
        sb.append("INPUT\n").append(toJson(input)).append(SECTION);
        sb.append("RULES\n");
        for (String r : rules) sb.append("- ").append(r).append("\n");
        sb.append(SECTION);
        sb.append("OUTPUT SCHEMA\n").append(outputSchema).append("\n");
        return sb.toString();
    }

    private String toJson(Object o) {
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(o);
        } catch (JsonProcessingException e) {
            return String.valueOf(o);
        }
    }

    /**
     * Reduce a heavy Jira issue payload to the fields that matter for LLM context.
     * Drops customfield_*, comments stream, and other noise.
     */
    private Map<String, Object> trimIssue(JsonNode issue) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (issue == null) return out;
        out.put("key", issue.path("key").asText(null));
        JsonNode fields = issue.path("fields");
        out.put("summary", fields.path("summary").asText(null));
        out.put("description", truncate(fields.path("description").asText(""), 1200));
        out.put("status", fields.path("status").path("name").asText(null));
        out.put("priority", fields.path("priority").path("name").asText(null));
        out.put("issueType", fields.path("issuetype").path("name").asText(null));
        out.put("storyPoint", fields.path(storyPointField).isNumber() ? fields.path(storyPointField).asDouble() : null);
        if (fields.path("labels").isArray()) {
            List<String> labels = new java.util.ArrayList<>();
            fields.path("labels").forEach(l -> labels.add(l.asText()));
            out.put("labels", labels);
        }
        return out;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...[truncated]";
    }
}
