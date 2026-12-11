package dev.saku.serverperformancehud.metrics;

public record PeriodMetrics(Double utilization, Double mspt, Double tps) {
    public static final PeriodMetrics EMPTY = new PeriodMetrics(null, null, null);

    public boolean isEmpty() {
        return utilization == null && mspt == null && tps == null;
    }
}
