package com.turkcell.jiracli.agile.decomposition.dto;

import java.util.List;

/**
 * Single technical subtask produced by AI decomposition (analiz §19).
 * type is one of: Frontend, Backend, Database, Integration, Testing, DevOps, Documentation.
 */
public record DecomposedTask(
        String type,
        String title,
        String description,
        double estimateHours,
        List<String> dependencies
) {
}
