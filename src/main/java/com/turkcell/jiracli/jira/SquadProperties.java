package com.turkcell.jiracli.jira;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "jira.squad")
public record SquadProperties(List<String> systemGroupPatterns) {

    public SquadProperties {
        if (systemGroupPatterns == null || systemGroupPatterns.isEmpty()) {
            systemGroupPatterns = List.of(
                    "(?i)jira-.*",
                    "(?i)confluence-.*",
                    "(?i)bitbucket-.*",
                    "(?i)stash-.*",
                    "(?i)atlassian-.*"
            );
        }
    }
}
