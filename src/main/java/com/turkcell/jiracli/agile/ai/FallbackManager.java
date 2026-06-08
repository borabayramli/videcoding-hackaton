package com.turkcell.jiracli.agile.ai;

import com.turkcell.jiracli.agile.planning.dto.BlockerAnalysis;
import com.turkcell.jiracli.agile.planning.dto.SizingEstimate;
import com.turkcell.jiracli.agile.review.dto.ExecutiveSummary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Deterministic fallbacks for when the LLM call fails or returns an invalid shape.
 * Returned objects are clearly marked low-confidence so callers/UI can flag them.
 */
@Component
public class FallbackManager {

    public SizingEstimate sizingFallback(double velocityAvg) {
        int sp = velocityAvg > 0 ? Math.max(1, (int) Math.round(velocityAvg / 6.0)) : 3;
        return new SizingEstimate(sp, 25, "High",
                "Fallback estimate — LLM unavailable or returned invalid JSON. Sized from team velocity heuristic.");
    }

    public BlockerAnalysis blockerFallback() {
        return new BlockerAnalysis(
                "Unable to analyze automatically — LLM unavailable.",
                "Medium",
                List.of(
                        "Investigate root cause manually",
                        "Talk to assignee and stakeholders",
                        "Retry analysis once LLM is available"));
    }

    public ExecutiveSummary executiveSummaryFallback(int completedSp, int plannedSp, int healthScore) {
        return new ExecutiveSummary(
                "Sprint summary unavailable",
                "Completed " + completedSp + " of " + plannedSp + " planned story points. Health score " + healthScore + "/100.",
                List.of("LLM-generated insights unavailable for this run"),
                List.of("Retry the sprint review when LLM is online"));
    }
}
