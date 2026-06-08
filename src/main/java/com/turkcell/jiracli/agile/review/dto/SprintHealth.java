package com.turkcell.jiracli.agile.review.dto;

/**
 * Sprint health score breakdown (analiz §27).
 * Each component is 0-100. healthScore = weighted total (0-100).
 */
public record SprintHealth(
        int velocityAchievement,
        int carryOver,
        int blockedTasks,
        int capacityBalance,
        int healthScore
) {
}
