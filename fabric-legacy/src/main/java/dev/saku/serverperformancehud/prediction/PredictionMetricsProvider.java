package dev.saku.serverperformancehud.prediction;

import dev.saku.serverperformancehud.metrics.DataSource;
import dev.saku.serverperformancehud.metrics.MetricsProvider;
import dev.saku.serverperformancehud.metrics.MetricsStore;
import dev.saku.serverperformancehud.metrics.PeriodMetrics;
import dev.saku.serverperformancehud.metrics.ServerMetrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.Optional;

/**
 * Estimates client-observable server performance from server time packet spacing.
 *
 * <p>TPS is measured. MSPT is derived as 1000/TPS: it hovers around 50ms at full speed (the
 * server's 50ms tick budget, including idle sleep) and becomes the real average tick time when
 * the server falls behind. Players, chunks and entities are client-observable values. Everything
 * here is an estimate and the HUD marks it as such.</p>
 */
public final class PredictionMetricsProvider implements MetricsProvider {
    private static final double LAG_THRESHOLD_TPS = 19.5;

    private final Minecraft minecraft;
    private final MetricsStore store;
    private final TpsEstimator estimator = new TpsEstimator();
    private boolean running;

    public PredictionMetricsProvider(Minecraft minecraft, MetricsStore store) {
        this.minecraft = minecraft;
        this.store = store;
    }

    public void onServerTimePacket(long nowNanos, String world, int x, int y, int z) {
        if (!running) return;
        Double tps = estimator.onServerTimePacket(nowNanos);
        if (tps == null) return;
        PeriodMetrics period = estimatePeriod(tps, estimator.rawTps());
        store.publish(new ServerMetrics(DataSource.PREDICTION, world, x, y, z,
                Map.of("rolling", period), clientChunks(), clientPlayers(), clientEntities(),
                System.currentTimeMillis()));
    }

    private static PeriodMetrics estimatePeriod(double tps, double rawTps) {
        // Use the unclamped tick rate for MSPT so the value can hover slightly around 50ms
        // (e.g. ~49.3 at a nominal 20 TPS), matching the measured packet spacing instead of
        // freezing at exactly 50.00. It is always an estimate and the HUD annotates it.
        double reference = rawTps > 0 ? rawTps : tps;
        double mspt = 1000.0 / Math.max(0.001, reference);
        // "Utilization" is the share of the 50ms tick budget that is exceeded: 0% at 20 TPS,
        // 100% at 10 TPS. It is a derived load indicator, not server CPU utilization.
        double overBudget = Math.max(0.0, Math.min(100.0, (mspt - 50.0) / 50.0 * 100.0));
        return new PeriodMetrics(overBudget, mspt, tps);
    }

    private Integer clientPlayers() {
        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null) return null;
        return connection.getOnlinePlayers().size();
    }

    private Integer clientChunks() {
        ClientLevel level = minecraft.level;
        if (level == null || level.getChunkSource() == null) return null;
        return level.getChunkSource().getLoadedChunksCount();
    }

    private Integer clientEntities() {
        ClientLevel level = minecraft.level;
        if (level == null) return null;
        int count = 0;
        for (Entity ignored : level.entitiesForRendering()) {
            count++;
        }
        return count;
    }

    public void resetBaseline() {
        estimator.reset();
    }

    @Override
    public void start() {
        running = true;
        estimator.reset();
        store.waiting("prediction");
    }

    @Override
    public void stop() {
        running = false;
        estimator.reset();
    }

    @Override
    public Optional<ServerMetrics> getLatestMetrics() {
        return store.latest();
    }

    public boolean isRunning() { return running; }
}
