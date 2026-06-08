package com.turkcell.jiracli.agile.decomposition.dto;

import java.util.List;

/**
 * Skill matrix entry (analiz §17).
 * capacity = weekly working hours, currentLoad = hours already committed,
 * availability 0.0..1.0 (1.0 = full available, 0.5 = half day off / partial).
 */
public record Developer(
        String name,
        List<String> skills,
        int capacity,
        int currentLoad,
        double availability
) {
    public double availableCapacityRatio() {
        if (capacity <= 0) return 0.0;
        double free = Math.max(0, capacity - currentLoad);
        return Math.min(1.0, free / capacity);
    }
}
