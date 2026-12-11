package dev.saku.serverperformancehud.config;

public enum DetectionState {
    UNKNOWN, PROBING, COMMAND, PREDICTION, FAILED;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
}
