package dev.saku.serverperformancehud.config;

import dev.saku.serverperformancehud.hud.HudTextProvider;
import dev.saku.serverperformancehud.metrics.DataSource;
import dev.saku.serverperformancehud.metrics.MetricsState;
import net.minecraft.network.chat.Component;

/** Resolves the existing translation keys into plain strings for the cached HUD model. */
public final class MinecraftTextProvider implements HudTextProvider {
    @Override
    public String metricLabel(HudField field) {
        return Component.translatable(field.translationKey()).getString();
    }

    @Override
    public String sourceName(DataSource source) {
        String key = source == DataSource.PREDICTION
                ? "server_performance_hud.status.estimated"
                : "server_performance_hud.status.server";
        return Component.translatable(key).getString();
    }

    @Override
    public String stateName(MetricsState state) {
        return Component.translatable(state.translationKey()).getString();
    }

    @Override
    public String statusLabel() {
        return Component.translatable("server_performance_hud.metric.status").getString();
    }
}
