package com.turkcell.jiracli.jira.dto;

import java.util.List;

public record SquadAmbiguousResponse(
        String reason,
        List<String> candidates
) {}
