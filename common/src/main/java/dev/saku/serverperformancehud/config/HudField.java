package dev.saku.serverperformancehud.config;

import java.util.Locale;

public enum HudField {
    TPS, MSPT, PING, UTILIZATION, WORLD, COORDINATES, CHUNKS, PLAYERS, ENTITIES, SOURCE, LAST_UPDATE;

    /** Translation key suffix used by existing lang files. */
    public String key() {
        return switch (this) {
            case UTILIZATION -> "utilization";
            case COORDINATES -> "coordinates";
            case LAST_UPDATE -> "last_update";
            default -> name().toLowerCase(Locale.ROOT);
        };
    }

    public String translationKey() {
        return "server_performance_hud.metric." + key();
    }

    /** Whether the value is a live performance number that can be graded. */
    public boolean isPerformanceMetric() {
        return this == TPS || this == MSPT || this == PING || this == UTILIZATION;
    }
}
