package com.turkcell.jiracli.agile.ai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Offline canned-response client. Active when {@code llm.provider=stub}.
 * Returns plausible JSON shapes based on heuristic prompt detection so
 * the rest of the pipeline (parser/validator/services) can be tested without
 * burning OpenAI tokens.
 */
@Component
@ConditionalOnProperty(name = "llm.provider", havingValue = "stub")
public class StubClient implements LlmService {

    @Override
    public String complete(String prompt) {
        String p = prompt == null ? "" : prompt;
        // Sırayı önemli: assignment ile decompose'ı karıştırmamak için en spesifik olandan başla.
        if (p.contains("Sprint Review") || p.contains("summaryTitle")) {
            return """
                {
                  "summaryTitle": "Sprint delivered 85% of planned scope",
                  "whatWeAchieved": "Team completed 25 of 30 planned story points. Two carry-over items remained due to integration dependencies.",
                  "risks": ["Integration dependency bottleneck", "Two blocked items unresolved"],
                  "recommendations": ["Schedule alignment meeting with upstream team", "Rebalance workload in next sprint"]
                }
                """;
        }
        if (p.contains("Assignment") || p.contains("\"owner\"")) {
            return """
                {
                  "assignments": [
                    {"task":"Backend API Development","owner":"Ahmet","alternative":"Burak","reason":"Strong Spring/Java match, available capacity."},
                    {"task":"Frontend Integration","owner":"Ayşe","alternative":"Ahmet","reason":"React expertise, low current load."}
                  ]
                }
                """;
        }
        if (p.contains("decompose") || p.contains("Decompose") || p.contains("technical subtasks")) {
            return """
                {
                  "storyKey":"STUB-1",
                  "tasks":[
                    {"type":"Backend","title":"REST endpoint implementation","description":"Create POST endpoint with validation.","estimateHours":6,"dependencies":[]},
                    {"type":"Frontend","title":"Form UI","description":"Build input form and wire to API.","estimateHours":4,"dependencies":["REST endpoint implementation"]},
                    {"type":"Testing","title":"Integration tests","description":"End-to-end test for happy path and 2 error cases.","estimateHours":3,"dependencies":["REST endpoint implementation","Form UI"]}
                  ]
                }
                """;
        }
        if (p.contains("blocker") || p.contains("Blocker") || p.contains("rootCause")) {
            return """
                {
                  "rootCause": "Stub response: external API contract not finalized",
                  "riskLevel": "Medium",
                  "recommendations": [
                    "Set OPENAI_API_KEY for real analysis",
                    "Schedule contract alignment meeting",
                    "Create mock service for parallel development"
                  ]
                }
                """;
        }
        // Default: sizing
        return """
            {
              "predictedStoryPoint": 5,
              "confidenceScore": 70,
              "riskLevel": "Medium",
              "reasoning": "Stub response. Configure OPENAI_API_KEY for real estimation."
            }
            """;
    }

    @Override
    public String providerName() {
        return "stub";
    }
}
