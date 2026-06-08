package com.turkcell.jiracli.agile.planning;

import com.turkcell.jiracli.agile.planning.dto.BlockerAnalysis;
import com.turkcell.jiracli.agile.planning.dto.BlockerRequest;
import com.turkcell.jiracli.agile.planning.dto.SizingEstimate;
import com.turkcell.jiracli.agile.planning.dto.SizingRequest;
import com.turkcell.jiracli.auth.BearerTokenFilter;
import com.turkcell.jiracli.auth.JiraCredentials;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EPIC-1 endpoints (analiz §32).
 *  POST /api/ai/predictive-sizing
 *  POST /api/ai/blocker-analysis
 */
@RestController
@RequestMapping("/api/ai")
public class PlanningController {

    private final PredictivePlanningService sizing;
    private final BlockerAnalysisService blocker;

    public PlanningController(PredictivePlanningService sizing, BlockerAnalysisService blocker) {
        this.sizing = sizing;
        this.blocker = blocker;
    }

    @PostMapping("/predictive-sizing")
    public SizingEstimate predictiveSizing(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @Valid @RequestBody SizingRequest request) {
        return sizing.estimate(request.issueKey(), creds);
    }

    @PostMapping("/blocker-analysis")
    public BlockerAnalysis blockerAnalysis(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @Valid @RequestBody BlockerRequest request) {
        return blocker.analyze(request.issueKey(), creds);
    }
}
