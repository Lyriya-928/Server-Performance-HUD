package dev.saku.serverperformancehud.metrics;

/** Unified data lifecycle state exposed to the HUD and boss bar. */
public enum MetricsState {
    /** Fresh data from a live provider. */
    CONNECTED,
    /** Connected, but no value has arrived yet. */
    WAITING,
    /** Data exists but is older than the configured stale timeout. */
    STALE,
    /** Not connected to any world/server. */
    DISCONNECTED,
    /** Collection or parsing failed; previously received data may still be shown. */
    ERROR;

    public String translationKey() {
        return "server_performance_hud.status." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
