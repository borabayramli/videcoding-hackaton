package com.turkcell.jiracli.agile.review;

import com.turkcell.jiracli.agile.decomposition.dto.Developer;
import com.turkcell.jiracli.agile.review.dto.SprintHealth;
import com.turkcell.jiracli.agile.review.dto.SprintSummary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Sprint Health Score (analiz §27).
 *
 *   healthScore =  0.40 * velocityAchievement
 *               +  0.20 * carryOverScore
 *               +  0.20 * blockedScore
 *               +  0.20 * capacityBalance
 *
 *  velocityAchievement = min(100, 100 * completedSp / plannedSp)
 *  carryOverScore      = max(0,   100 - 100 * carryOverSp / plannedSp)
 *  blockedScore        = max(0,   100 - 10  * blockedCount)
 *  capacityBalance     = 100 - stdev(developerLoadPercents) * 2     (100 = fully balanced)
 */
@Component
public class HealthScoreCalculator {

    public SprintHealth compute(SprintSummary summary, List<Developer> team) {
        int velocityAchievement = clampPct(summary.plannedSp() <= 0
                ? 0
                : Math.min(100, 100 * summary.completedSp() / summary.plannedSp()));

        int carryOver = clampPct(summary.plannedSp() <= 0
                ? 100
                : Math.max(0, 100 - 100 * summary.carryOverSp() / summary.plannedSp()));

        int blocked = clampPct(Math.max(0, 100 - 10 * summary.blockedCount()));

        int balance = capacityBalance(team);

        int total = (int) Math.round(
                0.40 * velocityAchievement
                        + 0.20 * carryOver
                        + 0.20 * blocked
                        + 0.20 * balance);

        return new SprintHealth(velocityAchievement, carryOver, blocked, balance, clampPct(total));
    }

    private static int capacityBalance(List<Developer> team) {
        if (team == null || team.isEmpty()) return 50;
        double[] loadPct = team.stream()
                .filter(d -> d.capacity() > 0)
                .mapToDouble(d -> 100.0 * d.currentLoad() / d.capacity())
                .toArray();
        if (loadPct.length == 0) return 50;
        double mean = 0;
        for (double v : loadPct) mean += v;
        mean /= loadPct.length;
        double variance = 0;
        for (double v : loadPct) variance += (v - mean) * (v - mean);
        variance /= loadPct.length;
        double stdev = Math.sqrt(variance);
        return clampPct((int) Math.round(100 - stdev * 2));
    }

    private static int clampPct(int v) {
        return Math.max(0, Math.min(100, v));
    }
}
