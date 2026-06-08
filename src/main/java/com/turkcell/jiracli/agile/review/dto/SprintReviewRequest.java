package com.turkcell.jiracli.agile.review.dto;

import jakarta.validation.constraints.NotBlank;

public record SprintReviewRequest(@NotBlank String sprintId) {
}
