package com.turkcell.jiracli.agile.velocity.dto;

import java.util.List;

public record VelocityReport(List<SprintVelocity> sprints, double average) {
}
