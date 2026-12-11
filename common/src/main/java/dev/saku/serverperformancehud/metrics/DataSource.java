package dev.saku.serverperformancehud.metrics;

public enum DataSource {
    PREDICTION, COMMAND, LOCAL;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
}
