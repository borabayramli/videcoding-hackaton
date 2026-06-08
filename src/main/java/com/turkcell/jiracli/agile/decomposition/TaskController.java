package com.turkcell.jiracli.agile.decomposition;

import com.turkcell.jiracli.agile.decomposition.dto.Assignment;
import com.turkcell.jiracli.agile.decomposition.dto.AssignmentRequest;
import com.turkcell.jiracli.agile.decomposition.dto.DecomposeRequest;
import com.turkcell.jiracli.agile.decomposition.dto.DecompositionResult;
import com.turkcell.jiracli.agile.decomposition.dto.Developer;
import com.turkcell.jiracli.auth.BearerTokenFilter;
import com.turkcell.jiracli.auth.JiraCredentials;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * EPIC-2 endpoints (analiz §32).
 *  POST /api/ai/decompose-task
 *  POST /api/ai/suggest-assignment
 *  GET  /api/team/skills          (skill matrix introspection)
 */
@RestController
public class TaskController {

    private final TaskDecompositionService decomposition;
    private final AssignmentService assignment;
    private final SkillMatrixProvider skillMatrix;

    public TaskController(TaskDecompositionService decomposition,
                          AssignmentService assignment,
                          SkillMatrixProvider skillMatrix) {
        this.decomposition = decomposition;
        this.assignment = assignment;
        this.skillMatrix = skillMatrix;
    }

    @PostMapping("/api/ai/decompose-task")
    public DecompositionResult decompose(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @Valid @RequestBody DecomposeRequest request) {
        return decomposition.decompose(request.storyKey(), creds);
    }

    @PostMapping("/api/ai/suggest-assignment")
    public Map<String, List<Assignment>> suggestAssignment(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds,
            @Valid @RequestBody AssignmentRequest request) {
        return Map.of("assignments", assignment.assign(request.tasks()));
    }

    @GetMapping("/api/team/skills")
    public List<Developer> skills(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds) {
        return skillMatrix.team();
    }
}
