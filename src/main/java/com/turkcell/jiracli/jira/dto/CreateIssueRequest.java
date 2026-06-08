package com.turkcell.jiracli.jira.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateIssueRequest(
        @NotBlank String projectKey,
        @NotBlank String summary,
        String description,
        String issueType
) {
}
