package com.turkcell.jiracli.agile.review.dto;

/**
 * Full sprint review payload returned by POST /api/ai/sprint-review.
 * Combines deterministic stats (summary + health) with LLM narrative (executive).
 */
public record SprintReviewResult(
        String sprintId,
        SprintSummary summary,
        SprintHealth health,
        ExecutiveSummary executive
) {
}
