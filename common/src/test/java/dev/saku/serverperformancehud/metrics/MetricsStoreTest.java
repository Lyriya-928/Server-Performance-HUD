package dev.saku.serverperformancehud.metrics;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetricsStoreTest {
    private static final long NOW = 1_700_000_000_000L;

    @Test
    void startsDisconnectedAndWaitsForFirstSample() {
        MetricsStore store = new MetricsStore();
        assertEquals(MetricsState.DISCONNECTED, store.state(NOW));
        store.waiting("requesting");
        assertEquals(MetricsState.WAITING, store.state(NOW));
        assertFalse(store.hasData());
    }

    @Test
    void publishPromotesToConnectedAndAgesToStale() {
        MetricsStore store = new MetricsStore();
        store.staleAfterMillis(5_000);
        store.publish(metrics(NOW));
        assertEquals(MetricsState.CONNECTED, store.state(NOW));
        assertEquals(MetricsState.CONNECTED, store.state(NOW + 4_000));
        assertEquals(MetricsState.STALE, store.state(NOW + 6_000));
        assertTrue(store.isStale(NOW + 6_000));
    }

    @Test
    void errorKeepsLastDataAndBumpsRevision() {
        MetricsStore store = new MetricsStore();
        store.publish(metrics(NOW));
        long revision = store.revision();
        store.error("timeout");
        assertEquals(MetricsState.ERROR, store.state(NOW));
        assertTrue(store.hasData());
        assertTrue(store.revision() > revision);
        assertEquals("timeout", store.detail());
    }

    @Test
    void disconnectClearsData() {
        MetricsStore store = new MetricsStore();
        store.publish(metrics(NOW));
        store.disconnect();
        assertEquals(MetricsState.DISCONNECTED, store.state(NOW));
        assertFalse(store.hasData());
    }

    private static ServerMetrics metrics(long timestamp) {
        return new ServerMetrics(DataSource.COMMAND, "world", 0, 0, 0,
                Map.of("15s", new PeriodMetrics(10.0, 10.0, 20.0)), 1, 2, 3, timestamp);
    }
}
