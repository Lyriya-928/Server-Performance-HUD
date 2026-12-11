package dev.saku.serverperformancehud.prediction;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TpsEstimatorTest {
    @Test
    void estimatesFromPacketSpacing() {
        TpsEstimator estimator = new TpsEstimator();
        assertNull(estimator.onServerTimePacket(0));
        assertEquals(20.0, estimator.onServerTimePacket(1_000_000_000L), 1e-9);
        assertEquals(10.0, estimator.onServerTimePacket(3_000_000_000L), 1e-9);
    }

    @Test
    void ignoresDuplicateAndOutOfOrderSamples() {
        TpsEstimator estimator = new TpsEstimator();
        estimator.onServerTimePacket(1_000_000_000L);
        estimator.onServerTimePacket(2_000_000_000L);
        assertEquals(20.0, estimator.lastEstimate(), 1e-9);
        estimator.onServerTimePacket(1_500_000_000L);
        assertEquals(20.0, estimator.lastEstimate(), 1e-9);
    }

    @Test
    void ignoresHugeStallsAndClampsToTwenty() {
        TpsEstimator estimator = new TpsEstimator();
        estimator.onServerTimePacket(0);
        estimator.onServerTimePacket(500_000_000L); // 0.5s: 40 tps clamped to 20
        assertEquals(20.0, estimator.lastEstimate(), 1e-9);
        estimator.onServerTimePacket(500_000_000L + 20_000_000_000L); // stall > 10s is ignored
        assertEquals(20.0, estimator.lastEstimate(), 1e-9);
    }

    @Test
    void rawTpsCanExceedTwentyForTheMsptEstimate() {
        TpsEstimator estimator = new TpsEstimator();
        estimator.onServerTimePacket(0);
        estimator.onServerTimePacket(980_000_000L);
        assertEquals(20.0, estimator.lastEstimate(), 1e-9);
        assertEquals(20.0 / 0.98, estimator.rawTps(), 1e-6);
    }

    @Test
    void resetClearsBaseline() {
        TpsEstimator estimator = new TpsEstimator();
        estimator.onServerTimePacket(0);
        estimator.onServerTimePacket(1_000_000_000L);
        estimator.reset();
        assertNull(estimator.lastEstimate());
        assertNull(estimator.onServerTimePacket(5_000_000_000L));
    }
}
