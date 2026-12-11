package dev.saku.serverperformancehud.config;

public final class ThresholdConfig {
    public double warningTps = 18.0;
    public double criticalTps = 15.0;
    public double warningMspt = 25.0;
    public double criticalMspt = 50.0;

    public void normalize() {
        warningTps = finite(warningTps, 18.0, 0.0, 20.0);
        criticalTps = finite(criticalTps, 15.0, 0.0, warningTps);
        warningMspt = finite(warningMspt, 25.0, 0.0, 1_000.0);
        criticalMspt = Math.max(warningMspt, finite(criticalMspt, 50.0, 0.0, 10_000.0));
    }

    private static double finite(double value, double fallback, double min, double max) {
        if (!Double.isFinite(value)) return fallback;
        return Math.max(min, Math.min(max, value));
    }
}
