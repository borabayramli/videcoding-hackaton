package com.turkcell.jiracli.agile.review;

import com.turkcell.jiracli.agile.review.dto.SprintHealth;
import com.turkcell.jiracli.agile.review.dto.SprintReviewRequest;
import com.turkcell.jiracli.agile.review.dto.SprintReviewResult;
import com.turkcell.jiracli.agile.review.dto.SprintSummary;
import com.turkcell.jiracli.auth.BearerTokenFilter;
import com.turkcell.jiracli.auth.JiraCredentials;
import com.turkcell.jiracli.agile.decomposition.SkillMatrixProvider;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EPIC-3 endpoints (analiz §32).
 *  POST /api/ai/sprint-review            — full review payload (summary + health + executive)
 *  GET  /api/sprints/{id}/summary        — just metrics
 *  GET  /api/sprints/{id}/health         — just health score breakdown
 */
@RestController
@RequestMapping("/api")
public class ReviewController {

    private final SprintReviewService reviewService;
    private final HealthScoreCalculator healthCalc;
    private final SkillMatrixProvider skillMatrix;

    public ReviewController(SprintReviewService reviewService,
                            HealthScoreCalculator healthCalc,
                            SkillMatrixProvider skillMatrix) {
        this.reviewService = reviewService;
        this.healthCalc = healthCalc;
        this.skillMatrix = skillMatrix;
    }

    @PostMapping("/ai/sprint-review")
    public SprintReviewResult sprintReview(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @Valid @RequestBody SprintReviewRequest request) {
        return reviewService.review(request.sprintId(), creds);
    }

    @GetMapping("/sprints/{id}/summary")
    public SprintSummary summary(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @PathVariable("id") String id) {
        return reviewService.computeSummary(id, creds);
    }

    @GetMapping("/sprints/{id}/health")
    public SprintHealth health(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @PathVariable("id") String id) {
        return healthCalc.compute(
                reviewService.computeSummary(id, creds),
                skillMatrix.team());
    }
}
