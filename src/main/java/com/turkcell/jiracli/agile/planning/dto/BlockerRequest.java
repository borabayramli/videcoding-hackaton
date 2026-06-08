package com.turkcell.jiracli.agile.planning.dto;

import jakarta.validation.constraints.NotBlank;

public record BlockerRequest(@NotBlank String issueKey) {
}
