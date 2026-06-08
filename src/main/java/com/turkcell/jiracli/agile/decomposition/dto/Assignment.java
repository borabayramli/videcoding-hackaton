package com.turkcell.jiracli.agile.decomposition.dto;

/**
 * Suggested assignment for a single task (analiz §22).
 * `reason` is LLM-generated narrative explaining why owner > alternative.
 */
public record Assignment(
        String task,
        String owner,
        String alternative,
        String reason
) {
}
