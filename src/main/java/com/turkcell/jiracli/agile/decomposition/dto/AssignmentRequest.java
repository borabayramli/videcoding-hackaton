package com.turkcell.jiracli.agile.decomposition.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record AssignmentRequest(@NotEmpty @Valid List<DecomposedTask> tasks) {
}
