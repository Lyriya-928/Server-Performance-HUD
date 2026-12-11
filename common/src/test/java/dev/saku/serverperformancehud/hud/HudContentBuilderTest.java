package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudField;
import dev.saku.serverperformancehud.config.HudSlotConfig;
import dev.saku.serverperformancehud.metrics.DataSource;
import dev.saku.serverperformancehud.metrics.MetricsState;
import dev.saku.serverperformancehud.metrics.PeriodMetrics;
import dev.saku.serverperformancehud.metrics.ServerMetrics;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudContentBuilderTest {
    private static final long NOW = 1_700_000_000_000L;
    private static final HudTextProvider TEXT = new HudTextProvider() {
        @Override public String metricLabel(HudField field) { return field.key(); }
        @Override public String sourceName(DataSource source) { return source.key(); }
        @Override public String stateName(MetricsState state) { return state.name(); }
        @Override public String statusLabel() { return "status"; }
    };

    @Test
    void formatsFreshCommandMetrics() {
        HudSlotConfig slot = slot(HudField.TPS, HudField.MSPT);
        ServerMetrics metrics = new ServerMetrics(DataSource.COMMAND, "world", 1, 64, 2,
                Map.of("15s", new PeriodMetrics(10.0, 10.0, 20.0)), 100, 3, 200, NOW);

        HudSlotContent content = HudContentBuilder.build(slot, metrics, MetricsState.CONNECTED, NOW + 500, 42, TEXT);

        assertEquals("20.00", value(content, HudField.TPS));
        assertEquals("10.00", value(content, HudField.MSPT));
        assertEquals(PerformanceStatusCalculator.Status.NORMAL, content.status());
        assertTrue(content.progress() > 0.8 && content.progress() <= 1.0);
        assertEquals(2, content.lines().size());
    }

    @Test
    void predictionDerivesFullSpeedMsptFromTps() {
        HudSlotConfig slot = slot(HudField.TPS, HudField.MSPT, HudField.UTILIZATION, HudField.SOURCE);
        ServerMetrics metrics = new ServerMetrics(DataSource.PREDICTION, "world", 0, 0, 0,
                Map.of("rolling", new PeriodMetrics(0.0, 50.0, 20.0)), null, null, null, NOW);

        HudSlotContent content = HudContentBuilder.build(slot, metrics, MetricsState.CONNECTED, NOW, null, TEXT);

        assertEquals("20.00", value(content, HudField.TPS));
        assertEquals("~50.00", value(content, HudField.MSPT));
        assertEquals("0.00%", value(content, HudField.UTILIZATION));
        assertEquals("prediction", value(content, HudField.SOURCE));
    }

    @Test
    void predictionDoesNotPaintHealthyServerRed() {
        HudSlotConfig slot = slot(HudField.TPS, HudField.MSPT, HudField.UTILIZATION);
        ServerMetrics metrics = new ServerMetrics(DataSource.PREDICTION, "world", 0, 0, 0,
                Map.of("rolling", new PeriodMetrics(0.3, 50.15, 19.94)), null, null, null, NOW);

        HudSlotContent content = HudContentBuilder.build(slot, metrics, MetricsState.CONNECTED, NOW, null, TEXT);

        assertEquals(PerformanceStatusCalculator.Status.NORMAL, content.status());
        assertEquals(PerformanceStatusCalculator.Status.NORMAL, line(content, HudField.MSPT).status());
        assertEquals(PerformanceStatusCalculator.Status.NORMAL, line(content, HudField.UTILIZATION).status());
    }

    @Test
    void predictionMsptMovesWithTheTpsEstimate() {
        HudSlotConfig slot = slot(HudField.TPS, HudField.MSPT);
        HudSlotContent fast = HudContentBuilder.build(slot,
                new ServerMetrics(DataSource.PREDICTION, "world", 0, 0, 0,
                        Map.of("rolling", new PeriodMetrics(0.0, 50.00, 20.00)), null, null, null, NOW),
                MetricsState.CONNECTED, NOW, null, TEXT);
        HudSlotContent slower = HudContentBuilder.build(slot,
                new ServerMetrics(DataSource.PREDICTION, "world", 0, 0, 0,
                        Map.of("rolling", new PeriodMetrics(0.1, 50.13, 19.95)), null, null, null, NOW),
                MetricsState.CONNECTED, NOW, null, TEXT);

        assertEquals("~50.00", value(fast, HudField.MSPT));
        assertEquals("~50.13", value(slower, HudField.MSPT));
    }

    @Test
    void predictionShowsEstimatesAndObservableCounts() {
        HudSlotConfig slot = slot(HudField.TPS, HudField.MSPT, HudField.UTILIZATION, HudField.PLAYERS);
        ServerMetrics metrics = new ServerMetrics(DataSource.PREDICTION, "world", 0, 0, 0,
                Map.of("rolling", new PeriodMetrics(33.33, 66.67, 15.0)), null, 8, null, NOW);

        HudSlotContent content = HudContentBuilder.build(slot, metrics, MetricsState.CONNECTED, NOW, null, TEXT);

        assertEquals("15.00", value(content, HudField.TPS));
        assertEquals("~66.67", value(content, HudField.MSPT));
        assertEquals("33.33%", value(content, HudField.UTILIZATION));
        assertEquals("8", value(content, HudField.PLAYERS));
    }

    @Test
    void predictionShowsClientChunkAndEntityCounts() {
        HudSlotConfig slot = slot(HudField.CHUNKS, HudField.ENTITIES, HudField.TPS);
        ServerMetrics metrics = new ServerMetrics(DataSource.PREDICTION, "world", 0, 0, 0,
                Map.of("rolling", new PeriodMetrics(null, null, 19.9)), 220, null, 640, NOW);

        HudSlotContent content = HudContentBuilder.build(slot, metrics, MetricsState.CONNECTED, NOW, null, TEXT);

        assertEquals("220", value(content, HudField.CHUNKS));
        assertEquals("640", value(content, HudField.ENTITIES));
    }

    @Test
    void marksStaleDataWithoutPretendingItIsFresh() {
        HudSlotConfig slot = slot(HudField.TPS);
        ServerMetrics metrics = new ServerMetrics(DataSource.COMMAND, "world", 0, 0, 0,
                Map.of("15s", new PeriodMetrics(10.0, 10.0, 20.0)), null, null, null, NOW - 20_000);

        HudSlotContent content = HudContentBuilder.build(slot, metrics, MetricsState.STALE, NOW, null, TEXT);

        assertEquals("20.00", value(content, HudField.TPS));
        assertEquals(PerformanceStatusCalculator.Status.UNKNOWN, line(content, HudField.TPS).status());
        HudLine status = content.lines().get(content.lines().size() - 1);
        assertTrue(status.isStatusLine());
        assertEquals("STALE", status.value());
    }

    @Test
    void rendersNoDataAsDashes() {
        HudSlotConfig slot = slot(HudField.TPS, HudField.MSPT, HudField.PING, HudField.WORLD,
                HudField.CHUNKS, HudField.PLAYERS, HudField.ENTITIES, HudField.LAST_UPDATE);
        HudSlotContent content = HudContentBuilder.build(slot, null, MetricsState.WAITING, NOW, null, TEXT);
        for (HudLine line : content.lines()) {
            if (line.isStatusLine()) continue;
            assertEquals("--", line.value(), line.field().name());
        }
        assertNotNull(content);
    }

    @Test
    void disconnectedRendersDashesEvenWithCachedMetrics() {
        HudSlotConfig slot = slot(HudField.TPS, HudField.SOURCE);
        ServerMetrics metrics = new ServerMetrics(DataSource.COMMAND, "world", 0, 0, 0,
                Map.of("15s", new PeriodMetrics(10.0, 10.0, 20.0)), null, null, null, NOW);
        HudSlotContent content = HudContentBuilder.build(slot, metrics, MetricsState.DISCONNECTED, NOW, 30, TEXT);
        assertEquals("--", value(content, HudField.TPS));
        assertEquals("--", value(content, HudField.SOURCE));
        assertEquals(PerformanceStatusCalculator.Status.UNKNOWN, content.status());
    }

    @Test
    void showsPingAndCoordinatesWhenAvailable() {
        HudSlotConfig slot = slot(HudField.PING, HudField.COORDINATES);
        ServerMetrics metrics = new ServerMetrics(DataSource.LOCAL, "world", -12, 70, 33,
                Map.of("rolling", new PeriodMetrics(20.0, 10.0, 20.0)), null, null, null, NOW);
        HudSlotContent content = HudContentBuilder.build(slot, metrics, MetricsState.CONNECTED, NOW, 55, TEXT);
        assertEquals("55ms", value(content, HudField.PING));
        assertEquals("-12, 70, 33", value(content, HudField.COORDINATES));
    }

    private static HudSlotConfig slot(HudField... fields) {
        HudSlotConfig slot = new HudSlotConfig();
        slot.enabled = true;
        slot.fields.clear();
        java.util.Collections.addAll(slot.fields, fields);
        slot.normalize(0);
        return slot;
    }

    private static HudLine lineOrNull(HudSlotContent content, HudField field) {
        for (HudLine line : content.lines()) {
            if (line.field() == field) return line;
        }
        return null;
    }

    private static HudLine line(HudSlotContent content, HudField field) {
        for (HudLine line : content.lines()) {
            if (line.field() == field) return line;
        }
        throw new AssertionError("missing line for " + field);
    }

    private static String value(HudSlotContent content, HudField field) {
        return line(content, field).value();
    }
}
