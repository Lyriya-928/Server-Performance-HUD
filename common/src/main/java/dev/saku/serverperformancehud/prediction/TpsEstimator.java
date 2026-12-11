package dev.saku.serverperformancehud.prediction;

/**
 * Estimates server TPS from the real-time spacing of {@code ClientboundSetTimePacket}
 * packets while making no claim about MSPT.
 */
public final class TpsEstimator {
    private boolean hasPrevious;
    private long previousNanos;
    private Double lastEstimate;
    private double lastRawTps;

    public Double onServerTimePacket(long nowNanos) {
        if (hasPrevious) {
            double seconds = (nowNanos - previousNanos) / 1_000_000_000.0;
            // A normal packet period is ~1s. Ignore duplicate/out-of-order and stall samples.
            if (seconds > 0.05 && seconds < 10.0) {
                lastRawTps = 20.0 / seconds;
                lastEstimate = Math.min(20.0, Math.max(0.0, lastRawTps));
            }
        }
        hasPrevious = true;
        previousNanos = nowNanos;
        return lastEstimate;
    }

    public Double lastEstimate() { return lastEstimate; }

    /** Unclamped estimate; above 20 when packet spacing jitters slightly short. */
    public double rawTps() { return lastRawTps; }

    public void reset() {
        hasPrevious = false;
        previousNanos = 0L;
        lastEstimate = null;
        lastRawTps = 0.0;
    }
}
