package dev.saku.serverperformancehud.config;

import java.util.Locale;

/** Vanilla boss bar colors, kept free of Minecraft types so the common module stays platform independent. */
public enum BarColor {
    PINK, BLUE, RED, GREEN, YELLOW, PURPLE, WHITE;

    public static BarColor parse(String value, BarColor fallback) {
        if (value == null) return fallback;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    public String serializedName() {
        return name();
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
