package dev.saku.serverperformancehud.config;

public enum HudStyle {
    COMPACT, PERFORMANCE_BARS, MINIMAL;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
}
