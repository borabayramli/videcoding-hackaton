package com.turkcell.jiracli.agile.planning.dto;

/**
 * Predictive sizing output (analiz §12).
 * fibonacciAligned story point + confidence (0-100) + risk + 1-2 sentence reasoning.
 */
public record SizingEstimate(
        int predictedStoryPoint,
        int confidenceScore,
        String riskLevel,
        String reasoning
) {
}
