package com.turkcell.jiracli.jira.dto;

import jakarta.validation.constraints.NotBlank;

public record CommentRequest(@NotBlank String body) {
}
