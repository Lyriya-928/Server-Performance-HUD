package dev.saku.serverperformancehud.config;

public enum HudMode {
    BOSSBAR, FLOATING;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
}
