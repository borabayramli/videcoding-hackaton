package com.turkcell.jiracli.agile.decomposition.dto;

import jakarta.validation.constraints.NotBlank;

public record DecomposeRequest(@NotBlank String storyKey) {
}
