package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudConfig;
import dev.saku.serverperformancehud.config.HudSlotConfig;
import dev.saku.serverperformancehud.metrics.MetricsState;
import dev.saku.serverperformancehud.metrics.MetricsStore;
import dev.saku.serverperformancehud.metrics.ServerMetrics;

import java.util.Objects;

/**
 * Rebuilds formatted HUD content only when the metrics revision, lifecycle state, ping or
 * config generation changes. Rendering therefore never formats strings or parses colors.
 */
public final class HudViewCache {
    private final MetricsStore store;
    private final HudTextProvider texts;
    private HudSlotView[] views = new HudSlotView[0];
    private long revision = Long.MIN_VALUE;
    private long generation = Long.MIN_VALUE;
    private MetricsState state;
    private Integer ping;

    public HudViewCache(MetricsStore store, HudTextProvider texts) {
        this.store = store;
        this.texts = texts;
    }

    public HudSlotView[] views(HudConfig config, long nowMillis, Integer pingMillis, long configGeneration) {
        MetricsState currentState = store.state(nowMillis);
        long currentRevision = store.revision();
        if (views.length == config.slots.length
                && currentRevision == revision
                && configGeneration == generation
                && currentState == state
                && Objects.equals(pingMillis, ping)) {
            return views;
        }
        ServerMetrics metrics = store.latestOrNull();
        HudSlotView[] rebuilt = new HudSlotView[config.slots.length];
        for (int i = 0; i < config.slots.length; i++) {
            HudSlotConfig slot = config.slots[i];
            if (!slot.enabled) {
                rebuilt[i] = HudSlotView.empty(i, slot);
                continue;
            }
            HudSlotContent content = HudContentBuilder.build(slot, metrics, currentState, nowMillis, pingMillis, texts);
            rebuilt[i] = HudSlotView.build(i, slot, content);
        }
        views = rebuilt;
        revision = currentRevision;
        generation = configGeneration;
        state = currentState;
        ping = pingMillis;
        return views;
    }

    public void invalidate() {
        revision = Long.MIN_VALUE;
    }
}
