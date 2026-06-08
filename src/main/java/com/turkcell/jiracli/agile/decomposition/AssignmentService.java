package com.turkcell.jiracli.agile.decomposition;

import com.fasterxml.jackson.databind.JsonNode;
import com.turkcell.jiracli.agile.ai.JsonParser;
import com.turkcell.jiracli.agile.ai.LlmService;
import com.turkcell.jiracli.agile.ai.PromptBuilder;
import com.turkcell.jiracli.agile.ai.ResponseValidator;
import com.turkcell.jiracli.agile.decomposition.dto.Assignment;
import com.turkcell.jiracli.agile.decomposition.dto.DecomposedTask;
import com.turkcell.jiracli.agile.decomposition.dto.Developer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * EPIC-2 part 2: Smart assignment.
 *
 * Algorithm (analiz §20-21):
 *  1. Deterministic score per (task, developer):
 *       score = 0.5 * skillMatch + 0.3 * availableCapacity + 0.2 * availability
 *  2. Top scorer = owner, runner-up = alternative.
 *  3. LLM is asked to write a human-readable `reason` honoring the scoring;
 *     if LLM is unavailable, a deterministic reason is produced.
 */
@Service
public class AssignmentService {

    private static final Logger log = LoggerFactory.getLogger(AssignmentService.class);

    /** Task-type → expected skill tokens (lowercased). */
    private static final Map<String, Set<String>> TYPE_TO_SKILLS = Map.of(
            "frontend", Set.of("react", "typescript", "javascript", "css", "html", "ui"),
            "backend", Set.of("java", "spring", "rest", "backend", "node", "python", "kotlin"),
            "database", Set.of("postgresql", "sql", "oracle", "mongodb", "db"),
            "integration", Set.of("kafka", "rest", "integration", "grpc", "messaging"),
            "testing", Set.of("testing", "selenium", "junit", "qa", "cypress", "test"),
            "devops", Set.of("devops", "docker", "kubernetes", "ci/cd", "linux", "k8s"),
            "documentation", Set.of("documentation", "writing", "docs"));

    private final SkillMatrixProvider skillMatrix;
    private final LlmService llm;
    private final PromptBuilder prompts;
    private final JsonParser parser;
    private final ResponseValidator validator;

    public AssignmentService(SkillMatrixProvider skillMatrix, LlmService llm,
                             PromptBuilder prompts, JsonParser parser, ResponseValidator validator) {
        this.skillMatrix = skillMatrix;
        this.llm = llm;
        this.prompts = prompts;
        this.parser = parser;
        this.validator = validator;
    }

    public List<Assignment> assign(List<DecomposedTask> tasks) {
        List<Developer> team = skillMatrix.team();
        if (team.isEmpty()) {
            log.warn("Skill matrix is empty; cannot assign tasks.");
            return tasks.stream()
                    .map(t -> new Assignment(t.title(), "UNASSIGNED", null,
                            "No developers configured in team.yml"))
                    .toList();
        }

        // Step 1: deterministic scoring per task → ranked candidates
        List<Map<String, Object>> scoredForPrompt = new ArrayList<>();
        Map<String, List<Ranked>> rankedByTask = new LinkedHashMap<>();
        for (DecomposedTask task : tasks) {
            List<Ranked> ranked = rankCandidates(task, team);
            rankedByTask.put(task.title(), ranked);
            scoredForPrompt.add(Map.of(
                    "task", task.title(),
                    "type", task.type(),
                    "topCandidates", ranked.stream().limit(3)
                            .map(r -> Map.of("name", r.dev.name(), "score", round(r.score)))
                            .toList()));
        }

        // Step 2: try LLM-generated reasons
        try {
            String prompt = prompts.buildAssignment(tasks, team, scoredForPrompt);
            String raw = llm.complete(prompt);
            JsonNode parsed = parser.parse(raw);
            if (validator.isValidAssignments(parsed)) {
                JsonNode arr = parsed.has("assignments") ? parsed.get("assignments") : parsed;
                List<Assignment> result = new ArrayList<>();
                for (JsonNode a : arr) {
                    result.add(new Assignment(
                            a.path("task").asText(),
                            a.path("owner").asText(),
                            a.path("alternative").asText(null),
                            a.path("reason").asText(deterministicReason(a.path("task").asText(), rankedByTask))));
                }
                return result;
            }
            log.warn("Assignment JSON invalid (provider={}); using deterministic fallback", llm.providerName());
        } catch (Exception e) {
            log.warn("Assignment LLM call failed ({}); using deterministic fallback", e.getMessage());
        }

        // Step 3: deterministic fallback
        return deterministicAssignments(rankedByTask);
    }

    // ---------- Scoring ----------

    private List<Ranked> rankCandidates(DecomposedTask task, List<Developer> team) {
        Set<String> required = TYPE_TO_SKILLS.getOrDefault(
                task.type() == null ? "" : task.type().toLowerCase(Locale.ROOT), Set.of());
        List<Ranked> ranked = new ArrayList<>();
        for (Developer d : team) {
            double skillMatch = computeSkillMatch(required, d.skills());
            double avail = d.availableCapacityRatio();
            double availability = d.availability();
            double score = 0.5 * skillMatch + 0.3 * avail + 0.2 * availability;
            ranked.add(new Ranked(d, score, skillMatch));
        }
        ranked.sort(Comparator.comparingDouble((Ranked r) -> r.score).reversed());
        return ranked;
    }

    private double computeSkillMatch(Set<String> requiredLower, List<String> devSkills) {
        if (requiredLower.isEmpty()) return 0.5;          // unknown type → neutral half-match
        long match = devSkills.stream()
                .map(s -> s.toLowerCase(Locale.ROOT))
                .filter(requiredLower::contains)
                .count();
        return Math.min(1.0, (double) match / requiredLower.size());
    }

    // ---------- Fallback assignment ----------

    private List<Assignment> deterministicAssignments(Map<String, List<Ranked>> rankedByTask) {
        List<Assignment> out = new ArrayList<>();
        for (Map.Entry<String, List<Ranked>> e : rankedByTask.entrySet()) {
            List<Ranked> ranked = e.getValue();
            if (ranked.isEmpty()) continue;
            Ranked owner = ranked.get(0);
            Ranked alt = ranked.size() > 1 ? ranked.get(1) : null;
            out.add(new Assignment(
                    e.getKey(),
                    owner.dev.name(),
                    alt != null ? alt.dev.name() : null,
                    String.format(Locale.ROOT, "score=%.2f, skill match=%.0f%%, free capacity=%.0f%%",
                            owner.score, owner.skillMatch * 100, owner.dev.availableCapacityRatio() * 100)));
        }
        return out;
    }

    private String deterministicReason(String taskTitle, Map<String, List<Ranked>> rankedByTask) {
        List<Ranked> r = rankedByTask.get(taskTitle);
        if (r == null || r.isEmpty()) return "Deterministic ranking unavailable.";
        Ranked top = r.get(0);
        return String.format(Locale.ROOT, "score=%.2f, free capacity=%.0f%%",
                top.score, top.dev.availableCapacityRatio() * 100);
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private record Ranked(Developer dev, double score, double skillMatch) {
    }
}
