package com.turkcell.jiracli.agile.review.dto;

/**
 * Sprint summary statistics (analiz §26).
 * completionRate is 0.0..1.0.
 */
public record SprintSummary(
        int plannedSp,
        int completedSp,
        int carryOverSp,
        int blockedCount,
        double completionRate
) {
}
