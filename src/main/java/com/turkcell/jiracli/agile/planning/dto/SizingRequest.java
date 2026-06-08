package com.turkcell.jiracli.agile.planning.dto;

import jakarta.validation.constraints.NotBlank;

public record SizingRequest(@NotBlank String issueKey) {
}
