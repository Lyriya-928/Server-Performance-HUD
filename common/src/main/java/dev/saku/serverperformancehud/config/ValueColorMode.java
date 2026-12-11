package dev.saku.serverperformancehud.config;

public enum ValueColorMode {
    STATIC, PERFORMANCE;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
}
