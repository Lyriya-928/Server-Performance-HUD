package dev.saku.serverperformancehud.hud;

import java.util.Locale;

/** Locale-stable metric formatting. All values are cached upstream; nothing here runs per frame in the hot path. */
public final class HudFormatter {
    private HudFormatter() { }

    public static String number(Double value) {
        return value == null || !Double.isFinite(value) ? "--" : String.format(Locale.ROOT, "%.2f", value);
    }

    public static String percent(Double value) {
        return value == null || !Double.isFinite(value) ? "--" : String.format(Locale.ROOT, "%.2f%%", value);
    }

    public static String integer(Integer value) {
        return value == null ? "--" : Integer.toString(value);
    }

    public static String ping(Integer millis) {
        return millis == null ? "--" : millis + "ms";
    }

    public static String coordinates(Integer x, Integer y, Integer z) {
        if (x == null || y == null || z == null) return "--";
        return x + ", " + y + ", " + z;
    }

    public static String age(long nowMillis, long timestamp) {
        return String.format(Locale.ROOT, "%.1fs", Math.max(0L, nowMillis - timestamp) / 1000.0);
    }
}
