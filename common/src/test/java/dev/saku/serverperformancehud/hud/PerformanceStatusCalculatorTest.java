package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudField;
import dev.saku.serverperformancehud.config.MetricThresholdConfig;
import dev.saku.serverperformancehud.config.ThresholdConfig;
import dev.saku.serverperformancehud.metrics.PeriodMetrics;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PerformanceStatusCalculatorTest {
    private static final ThresholdConfig THRESHOLDS = new ThresholdConfig();
    private static final MetricThresholdConfig METRIC = new MetricThresholdConfig();

    @Test
    void gradesPeriodMetrics() {
        assertEquals(PerformanceStatusCalculator.Status.NORMAL,
                PerformanceStatusCalculator.calculate(new PeriodMetrics(10.0, 10.0, 20.0), THRESHOLDS).status());
        assertEquals(PerformanceStatusCalculator.Status.WARNING,
                PerformanceStatusCalculator.calculate(new PeriodMetrics(90.0, 30.0, 20.0), THRESHOLDS).status());
        assertEquals(PerformanceStatusCalculator.Status.CRITICAL,
                PerformanceStatusCalculator.calculate(new PeriodMetrics(100.0, 60.0, 10.0), THRESHOLDS).status());
        assertEquals(PerformanceStatusCalculator.Status.UNKNOWN,
                PerformanceStatusCalculator.calculate(null, THRESHOLDS).status());
        assertEquals(PerformanceStatusCalculator.Status.UNKNOWN,
                PerformanceStatusCalculator.calculate(new PeriodMetrics(null, null, null), THRESHOLDS).status());
    }

    @Test
    void gradesIndividualMetrics() {
        assertEquals(PerformanceStatusCalculator.Status.NORMAL,
                PerformanceStatusCalculator.metricStatus(HudField.TPS, 19.0, METRIC));
        assertEquals(PerformanceStatusCalculator.Status.CRITICAL,
                PerformanceStatusCalculator.metricStatus(HudField.TPS, 10.0, METRIC));
        assertEquals(PerformanceStatusCalculator.Status.WARNING,
                PerformanceStatusCalculator.metricStatus(HudField.MSPT, 30.0, METRIC));
        assertEquals(PerformanceStatusCalculator.Status.CRITICAL,
                PerformanceStatusCalculator.metricStatus(HudField.PING, 150.0, METRIC));
        assertEquals(PerformanceStatusCalculator.Status.UNKNOWN,
                PerformanceStatusCalculator.metricStatus(HudField.TPS, null, METRIC));
        assertEquals(PerformanceStatusCalculator.Status.UNKNOWN,
                PerformanceStatusCalculator.metricStatus(HudField.WORLD, null, METRIC));
    }

    @Test
    void progressStaysWithinUnitRange() {
        PerformanceStatusCalculator.Result low =
                PerformanceStatusCalculator.calculate(new PeriodMetrics(100.0, 500.0, 0.0), THRESHOLDS);
        PerformanceStatusCalculator.Result high =
                PerformanceStatusCalculator.calculate(new PeriodMetrics(0.0, 0.0, 20.0), THRESHOLDS);
        assertEquals(0.0, low.progress(), 1e-9);
        assertEquals(1.0, high.progress(), 1e-9);
    }
}
