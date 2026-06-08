package com.turkcell.jiracli.agile.velocity;

import com.fasterxml.jackson.databind.JsonNode;
import com.turkcell.jiracli.agile.velocity.dto.SprintVelocity;
import com.turkcell.jiracli.agile.velocity.dto.VelocityReport;
import com.turkcell.jiracli.auth.JiraCredentials;
import com.turkcell.jiracli.jira.JiraClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Computes team velocity from closed sprint issues. For hackathon scope we
 * approximate: take Done issues in the last 90 days, sum story points,
 * divide by an estimated number of sprints. Override the JQL in config.
 *
 * Analiz §10 formula: Velocity = sum of Done story points per sprint.
 */
@Service
public class VelocityService {

    private static final Logger log = LoggerFactory.getLogger(VelocityService.class);

    private final JiraClient jiraClient;
    private final String closedSprintsJql;
    private final String storyPointField;
    private final int sprintCount;
    private final int maxResults;
    private final double fallbackAverage;

    public VelocityService(
            JiraClient jiraClient,
            @Value("${agile.closed-sprints-jql}") String closedSprintsJql,
            @Value("${agile.story-point-field}") String storyPointField,
            @Value("${agile.velocity-last-n-sprints:4}") int sprintCount,
            @Value("${agile.max-results:50}") int maxResults,
            @Value("${agile.velocity-fallback-average:28.5}") double fallbackAverage) {
        this.jiraClient = jiraClient;
        this.closedSprintsJql = closedSprintsJql;
        this.storyPointField = storyPointField;
        this.sprintCount = Math.max(1, sprintCount);
        this.maxResults = maxResults;
        this.fallbackAverage = fallbackAverage;
    }

    public VelocityReport compute(JiraCredentials creds) {
        try {
            JsonNode result = jiraClient.search(creds.basicAuthHeader(), closedSprintsJql, maxResults);
            double totalSp = 0.0;
            int count = 0;
            for (JsonNode issue : result.path("issues")) {
                JsonNode sp = issue.path("fields").path(storyPointField);
                if (sp.isNumber()) {
                    totalSp += sp.asDouble();
                    count++;
                }
            }
            double avg = totalSp / sprintCount;
            log.debug("Velocity computed: {} Done issues, total {} SP, avg {} (over {} sprints)",
                    count, totalSp, avg, sprintCount);
            if (count == 0) {
                return new VelocityReport(List.of(), fallbackAverage);
            }
            // Single aggregated bucket — UI can break this out when board API is added.
            List<SprintVelocity> sprints = new ArrayList<>();
            sprints.add(new SprintVelocity("Last " + sprintCount + " sprints (aggregate)", totalSp));
            return new VelocityReport(sprints, avg);
        } catch (Exception e) {
            log.warn("Velocity compute failed ({}), using fallback {}", e.getMessage(), fallbackAverage);
            return new VelocityReport(List.of(), fallbackAverage);
        }
    }

    public double average(JiraCredentials creds) {
        return compute(creds).average();
    }
}
