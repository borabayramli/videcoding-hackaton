package com.turkcell.jiracli.agile.planning.dto;

import java.util.List;

/**
 * Blocker analysis output (analiz §13).
 */
public record BlockerAnalysis(
        String rootCause,
        String riskLevel,
        List<String> recommendations
) {
}
