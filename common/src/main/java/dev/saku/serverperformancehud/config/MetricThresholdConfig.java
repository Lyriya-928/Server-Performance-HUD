package dev.saku.serverperformancehud.config;

public final class MetricThresholdConfig {
    public double warningTps = 18.0;
    public double criticalTps = 15.0;
    public double warningMspt = 25.0;
    public double criticalMspt = 50.0;
    public double warningPing = 50.0;
    public double criticalPing = 100.0;
    public double warningUtilization = 85.0;
    public double criticalUtilization = 100.0;

    public void normalize() {
        warningTps = finite(warningTps, 18.0, 0.0, 20.0);
        criticalTps = finite(criticalTps, 15.0, 0.0, warningTps);
        warningMspt = finite(warningMspt, 25.0, 0.0, 1_000.0);
        criticalMspt = Math.max(warningMspt, finite(criticalMspt, 50.0, 0.0, 10_000.0));
        warningPing = finite(warningPing, 50.0, 0.0, 10_000.0);
        criticalPing = Math.max(warningPing, finite(criticalPing, 100.0, 0.0, 60_000.0));
        warningUtilization = finite(warningUtilization, 85.0, 0.0, 100.0);
        criticalUtilization = Math.max(warningUtilization, finite(criticalUtilization, 100.0, 0.0, 100.0));
    }

    private static double finite(double value, double fallback, double min, double max) {
        if (!Double.isFinite(value)) return fallback;
        return Math.max(min, Math.min(max, value));
    }
}
