package dev.saku.serverperformancehud.config;

public enum HudPosition {
    TOP_LEFT, TOP_CENTER, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    public boolean isBottom() {
        return this == BOTTOM_LEFT || this == BOTTOM_CENTER || this == BOTTOM_RIGHT;
    }

    public boolean isCenter() { return this == TOP_CENTER || this == BOTTOM_CENTER; }
}
