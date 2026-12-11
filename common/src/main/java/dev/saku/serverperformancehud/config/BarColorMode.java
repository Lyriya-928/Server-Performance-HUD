package dev.saku.serverperformancehud.config;

public enum BarColorMode {
    STATIC, PERFORMANCE, CUSTOM_PERFORMANCE;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
}
