package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudField;
import dev.saku.serverperformancehud.metrics.DataSource;
import dev.saku.serverperformancehud.metrics.MetricsState;

/** Supplies localized labels so the content builder stays platform independent. */
public interface HudTextProvider {
    String metricLabel(HudField field);

    String sourceName(DataSource source);

    String stateName(MetricsState state);

    String statusLabel();
}
