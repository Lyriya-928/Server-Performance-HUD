package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudField;
import dev.saku.serverperformancehud.config.HudSlotConfig;
import dev.saku.serverperformancehud.metrics.DataSource;
import dev.saku.serverperformancehud.metrics.MetricsState;
import dev.saku.serverperformancehud.metrics.PeriodMetrics;
import dev.saku.serverperformancehud.metrics.ServerMetrics;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns one metrics snapshot into formatted HUD lines.
 *
 * <p>Rules that matter for correctness:</p>
 * <ul>
 *   <li>Missing data renders as {@code --}, never as {@code 0}.</li>
 *   <li>MSPT / utilization are never derived for prediction-only data.</li>
 *   <li>Stale data is still shown but never graded as fresh; a status line explains the state.</li>
 *   <li>Disconnected means every metric renders as {@code --}.</li>
 * </ul>
 */
public final class HudContentBuilder {
    private HudContentBuilder() { }

    public static HudSlotContent build(HudSlotConfig slot, ServerMetrics metrics, MetricsState state,
                                       long nowMillis, Integer pingMillis, HudTextProvider text) {
        boolean disconnected = state == MetricsState.DISCONNECTED;
        boolean fresh = state == MetricsState.CONNECTED;
        PeriodMetrics period = disconnected ? null : selectPeriod(metrics, slot.period);

        boolean prediction = metrics != null && metrics.source() == DataSource.PREDICTION;
        List<HudLine> lines = new ArrayList<>(slot.fields.size() + 1);
        for (HudField field : slot.fields) {
            String value = value(field, metrics, period, disconnected, nowMillis, pingMillis, text);
            if (value == null) continue;
            Double numeric = numeric(field, metrics, period, disconnected, pingMillis);
            PerformanceStatusCalculator.Status status;
            if (!fresh) {
                status = PerformanceStatusCalculator.Status.UNKNOWN;
            } else if (prediction && field == HudField.MSPT) {
                // The predicted MSPT is a tick-cadence proxy, not a processing time: grade the
                // line with the TPS thresholds so a healthy server stays green instead of red.
                status = PerformanceStatusCalculator.metricStatus(HudField.TPS,
                        period == null ? null : period.tps(), slot.metricThresholds);
            } else {
                status = PerformanceStatusCalculator.metricStatus(field, numeric, slot.metricThresholds);
            }
            lines.add(new HudLine(field, text.metricLabel(field), value, status));
        }

        if (slot.showStale && state != MetricsState.CONNECTED) {
            lines.add(new HudLine(null, text.statusLabel(), text.stateName(state), stateStatus(state)));
        }

        PeriodMetrics barPeriod = prediction && period != null
                ? new PeriodMetrics(period.utilization(), null, period.tps()) : period;
        PerformanceStatusCalculator.Result result = disconnected
                ? PerformanceStatusCalculator.Result.UNKNOWN
                : PerformanceStatusCalculator.calculate(barPeriod, slot.thresholds);
        // Stale/waiting/error data must never be graded as a healthy live state.
        PerformanceStatusCalculator.Status status = state == MetricsState.CONNECTED
                ? result.status() : PerformanceStatusCalculator.Status.UNKNOWN;
        return new HudSlotContent(slot, lines, status, result.progress());
    }

    private static PerformanceStatusCalculator.Status stateStatus(MetricsState state) {
        return switch (state) {
            case CONNECTED -> PerformanceStatusCalculator.Status.NORMAL;
            case WAITING, STALE -> PerformanceStatusCalculator.Status.WARNING;
            case ERROR -> PerformanceStatusCalculator.Status.CRITICAL;
            case DISCONNECTED -> PerformanceStatusCalculator.Status.UNKNOWN;
        };
    }

    /**
     * Prediction MSPT is derived from the measured tick cadence, so it is prefixed with
     * {@code ~} to distinguish it from a server-reported value. It still moves with the live
     * TPS estimate instead of being a constant placeholder.
     */
    private static String msptValue(ServerMetrics metrics, PeriodMetrics period) {
        if (period == null || period.mspt() == null) return "--";
        String value = HudFormatter.number(period.mspt());
        return metrics != null && metrics.source() == DataSource.PREDICTION ? "~" + value : value;
    }

    private static PeriodMetrics selectPeriod(ServerMetrics metrics, String period) {
        if (metrics == null) return null;
        PeriodMetrics value = metrics.period(period);
        return value != null ? value : metrics.firstPeriod();
    }

    private static Double numeric(HudField field, ServerMetrics metrics, PeriodMetrics period,
                                  boolean disconnected, Integer pingMillis) {
        if (disconnected) return null;
        return switch (field) {
            case TPS -> period == null ? null : period.tps();
            case MSPT -> metrics == null || period == null ? null : period.mspt();
            case UTILIZATION -> metrics == null || period == null ? null : period.utilization();
            case PING -> pingMillis == null ? null : pingMillis.doubleValue();
            default -> null;
        };
    }

    private static String value(HudField field, ServerMetrics metrics, PeriodMetrics period,
                                boolean disconnected, long nowMillis, Integer pingMillis, HudTextProvider text) {
        return switch (field) {
            case TPS -> disconnected ? "--" : HudFormatter.number(period == null ? null : period.tps());
            case MSPT -> disconnected || metrics == null
                    ? "--" : msptValue(metrics, period);
            case UTILIZATION -> disconnected || metrics == null
                    ? "--" : HudFormatter.percent(period == null ? null : period.utilization());
            case PING -> HudFormatter.ping(pingMillis);
            case WORLD -> disconnected || metrics == null || metrics.world() == null || metrics.world().isBlank()
                    ? "--" : metrics.world();
            case COORDINATES -> disconnected || metrics == null ? "--"
                    : HudFormatter.coordinates(metrics.x(), metrics.y(), metrics.z());
            case CHUNKS -> disconnected || metrics == null ? "--" : HudFormatter.integer(metrics.chunks());
            case PLAYERS -> disconnected || metrics == null ? "--" : HudFormatter.integer(metrics.players());
            case ENTITIES -> disconnected || metrics == null ? "--" : HudFormatter.integer(metrics.entities());
            case SOURCE -> disconnected || metrics == null ? "--" : text.sourceName(metrics.source());
            case LAST_UPDATE -> disconnected || metrics == null ? "--" : HudFormatter.age(nowMillis, metrics.timestamp());
        };
    }
}
