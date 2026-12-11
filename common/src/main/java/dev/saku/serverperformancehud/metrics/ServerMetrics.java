package dev.saku.serverperformancehud.metrics;

import java.util.Map;

public record ServerMetrics(DataSource source, String world, int x, int y, int z,
                            Map<String, PeriodMetrics> periods, Integer chunks,
                            Integer players, Integer entities, long timestamp) {
    public ServerMetrics {
        periods = periods == null ? Map.of() : Map.copyOf(periods);
    }

    public PeriodMetrics period(String name) {
        return periods.get(name);
    }

    /** First available period, used as a fallback when the configured period is missing. */
    public PeriodMetrics firstPeriod() {
        return periods.isEmpty() ? null : periods.values().iterator().next();
    }

    public boolean hasPeriodData() {
        for (PeriodMetrics value : periods.values()) {
            if (value != null && !value.isEmpty()) return true;
        }
        return false;
    }

    public boolean isEstimated() {
        return source == DataSource.PREDICTION;
    }
}
