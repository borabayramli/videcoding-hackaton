package com.turkcell.jiracli.jira.dto;

import jakarta.validation.constraints.NotBlank;

public record TransitionRequest(@NotBlank String transitionId) {
}
