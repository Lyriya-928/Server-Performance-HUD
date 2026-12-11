package dev.saku.serverperformancehud.config;

public enum ServerMode {
    AUTO, PREDICTION, COMMAND;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
}
