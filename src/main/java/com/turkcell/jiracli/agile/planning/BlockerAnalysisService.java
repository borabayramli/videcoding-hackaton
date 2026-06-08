package com.turkcell.jiracli.agile.planning;

import com.fasterxml.jackson.databind.JsonNode;
import com.turkcell.jiracli.agile.ai.FallbackManager;
import com.turkcell.jiracli.agile.ai.JsonParser;
import com.turkcell.jiracli.agile.ai.LlmService;
import com.turkcell.jiracli.agile.ai.PromptBuilder;
import com.turkcell.jiracli.agile.ai.ResponseValidator;
import com.turkcell.jiracli.agile.planning.dto.BlockerAnalysis;
import com.turkcell.jiracli.auth.JiraCredentials;
import com.turkcell.jiracli.jira.JiraClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * EPIC-1 (alt-modül): Blocker root cause + recommendations (analiz §13).
 */
@Service
public class BlockerAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(BlockerAnalysisService.class);
    private static final int RECENT_COMMENTS_TO_KEEP = 5;
    private static final int COMMENT_MAX_CHARS = 500;

    private final JiraClient jiraClient;
    private final LlmService llm;
    private final PromptBuilder prompts;
    private final JsonParser parser;
    private final ResponseValidator validator;
    private final FallbackManager fallback;

    public BlockerAnalysisService(JiraClient jiraClient, LlmService llm, PromptBuilder prompts,
                                  JsonParser parser, ResponseValidator validator, FallbackManager fallback) {
        this.jiraClient = jiraClient;
        this.llm = llm;
        this.prompts = prompts;
        this.parser = parser;
        this.validator = validator;
        this.fallback = fallback;
    }

    public BlockerAnalysis analyze(String issueKey, JiraCredentials creds) {
        try {
            JsonNode issue = jiraClient.issue(creds.basicAuthHeader(), issueKey);
            List<String> comments = recentCommentBodies(issue);
            String prompt = prompts.buildBlocker(issue, comments);
            String raw = llm.complete(prompt);
            JsonNode parsed = parser.parse(raw);
            if (!validator.isValidBlocker(parsed)) {
                log.warn("Blocker JSON invalid for {} (provider={}); fallback", issueKey, llm.providerName());
                return fallback.blockerFallback();
            }
            List<String> recs = new ArrayList<>();
            parsed.path("recommendations").forEach(r -> recs.add(r.asText()));
            return new BlockerAnalysis(
                    parsed.get("rootCause").asText(),
                    parsed.get("riskLevel").asText(),
                    recs);
        } catch (Exception e) {
            log.warn("Blocker analysis failed for {}: {}", issueKey, e.getMessage());
            return fallback.blockerFallback();
        }
    }

    /**
     * Pulls up to RECENT_COMMENTS_TO_KEEP newest comment bodies from a Jira issue payload.
     * Jira returns comments in {@code fields.comment.comments[]} ascending; we take the tail.
     */
    private List<String> recentCommentBodies(JsonNode issue) {
        List<String> all = new ArrayList<>();
        JsonNode comments = issue.path("fields").path("comment").path("comments");
        if (!comments.isArray()) return all;
        Iterator<JsonNode> it = comments.iterator();
        while (it.hasNext()) {
            JsonNode c = it.next();
            String body = c.path("body").asText("");
            if (body.length() > COMMENT_MAX_CHARS) body = body.substring(0, COMMENT_MAX_CHARS) + "...";
            String author = c.path("author").path("displayName").asText("");
            all.add(author.isBlank() ? body : (author + ": " + body));
        }
        int from = Math.max(0, all.size() - RECENT_COMMENTS_TO_KEEP);
        return all.subList(from, all.size());
    }
}
