package com.turkcell.jiracli.agile.review.dto;

import java.util.List;

/**
 * Executive sprint summary (analiz §29).
 */
public record ExecutiveSummary(
        String summaryTitle,
        String whatWeAchieved,
        List<String> risks,
        List<String> recommendations
) {
}
