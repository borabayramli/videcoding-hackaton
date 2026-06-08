package com.turkcell.jiracli.agile.decomposition;

import com.fasterxml.jackson.databind.JsonNode;
import com.turkcell.jiracli.agile.ai.JsonParser;
import com.turkcell.jiracli.agile.ai.LlmService;
import com.turkcell.jiracli.agile.ai.PromptBuilder;
import com.turkcell.jiracli.agile.ai.ResponseValidator;
import com.turkcell.jiracli.agile.decomposition.dto.DecomposedTask;
import com.turkcell.jiracli.agile.decomposition.dto.DecompositionResult;
import com.turkcell.jiracli.auth.JiraCredentials;
import com.turkcell.jiracli.jira.JiraClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * EPIC-2 part 1: AI decomposition of a Jira story into technical subtasks (analiz §18-19).
 */
@Service
public class TaskDecompositionService {

    private static final Logger log = LoggerFactory.getLogger(TaskDecompositionService.class);

    private final JiraClient jiraClient;
    private final LlmService llm;
    private final PromptBuilder prompts;
    private final JsonParser parser;
    private final ResponseValidator validator;

    public TaskDecompositionService(JiraClient jiraClient, LlmService llm, PromptBuilder prompts,
                                    JsonParser parser, ResponseValidator validator) {
        this.jiraClient = jiraClient;
        this.llm = llm;
        this.prompts = prompts;
        this.parser = parser;
        this.validator = validator;
    }

    public DecompositionResult decompose(String storyKey, JiraCredentials creds) {
        try {
            JsonNode story = jiraClient.issue(creds.basicAuthHeader(), storyKey);
            String prompt = prompts.buildDecomposition(story);
            String raw = llm.complete(prompt);
            JsonNode parsed = parser.parse(raw);
            if (!validator.isValidDecomposition(parsed)) {
                log.warn("Decomposition JSON invalid for {} (provider={}); using fallback",
                        storyKey, llm.providerName());
                return fallback(storyKey);
            }
            List<DecomposedTask> tasks = new ArrayList<>();
            for (JsonNode t : parsed.path("tasks")) {
                List<String> deps = new ArrayList<>();
                t.path("dependencies").forEach(d -> deps.add(d.asText()));
                tasks.add(new DecomposedTask(
                        t.path("type").asText("Backend"),
                        t.path("title").asText(""),
                        t.path("description").asText(""),
                        t.path("estimateHours").asDouble(4),
                        deps));
            }
            return new DecompositionResult(storyKey, tasks);
        } catch (Exception e) {
            log.warn("Decomposition failed for {}: {}", storyKey, e.getMessage());
            return fallback(storyKey);
        }
    }

    private DecompositionResult fallback(String storyKey) {
        return new DecompositionResult(storyKey, List.of(
                new DecomposedTask("Backend",
                        "Manual decomposition required",
                        "LLM unavailable or returned invalid JSON. Please break this story down manually.",
                        8.0, List.of())));
    }
}
