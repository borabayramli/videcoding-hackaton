package com.turkcell.jiracli.agile.decomposition.dto;

import java.util.List;

public record DecompositionResult(
        String storyKey,
        List<DecomposedTask> tasks
) {
}
