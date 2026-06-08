package com.turkcell.jiracli.agile.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Lightweight schema-shape validator for LLM JSON outputs.
 * Each {@code isValid*} method checks required fields exist and ranges/enums
 * are plausible. Not a full JSON-schema engine — hackathon-grade.
 */
@Component
public class ResponseValidator {

    private static final Set<String> RISK_LEVELS = Set.of("Low", "Medium", "High");

    public boolean isValidSizing(JsonNode n) {
        return n != null
                && n.hasNonNull("predictedStoryPoint")
                && n.get("predictedStoryPoint").canConvertToInt()
                && n.hasNonNull("confidenceScore")
                && between(n.get("confidenceScore").asInt(-1), 0, 100)
                && n.hasNonNull("riskLevel")
                && RISK_LEVELS.contains(n.get("riskLevel").asText())
                && n.hasNonNull("reasoning");
    }

    public boolean isValidBlocker(JsonNode n) {
        return n != null
                && n.hasNonNull("rootCause")
                && n.hasNonNull("riskLevel")
                && RISK_LEVELS.contains(n.get("riskLevel").asText())
                && n.hasNonNull("recommendations")
                && n.get("recommendations").isArray();
    }

    public boolean isValidDecomposition(JsonNode n) {
        if (n == null) return false;
        JsonNode tasks = n.get("tasks");
        if (tasks == null || !tasks.isArray() || tasks.size() == 0) return false;
        for (JsonNode t : tasks) {
            if (!t.hasNonNull("type") || !t.hasNonNull("title")) return false;
        }
        return true;
    }

    public boolean isValidAssignments(JsonNode n) {
        if (n == null) return false;
        JsonNode arr = n.has("assignments") ? n.get("assignments") : n;
        if (!arr.isArray() || arr.size() == 0) return false;
        for (JsonNode a : arr) {
            if (!a.hasNonNull("task") || !a.hasNonNull("owner")) return false;
        }
        return true;
    }

    public boolean isValidExecutiveSummary(JsonNode n) {
        return n != null
                && n.hasNonNull("summaryTitle")
                && n.hasNonNull("whatWeAchieved")
                && n.has("risks") && n.get("risks").isArray()
                && n.has("recommendations") && n.get("recommendations").isArray();
    }

    public List<String> missingFields(JsonNode n, List<String> required) {
        return required.stream()
                .filter(f -> n == null || !n.hasNonNull(f))
                .toList();
    }

    private static boolean between(int v, int min, int max) {
        return v >= min && v <= max;
    }
}
