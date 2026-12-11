package dev.saku.serverperformancehud.config;

/**
 * Per-field text colors. Hex strings are kept because they are part of the existing
 * config format; resolved ARGB values are cached by {@link #normalize()} so the render
 * path never has to parse strings per frame.
 */
public final class HudTextStyle {
    public String labelColor = "#B0B0B0";
    public ValueColorMode valueColorMode = ValueColorMode.PERFORMANCE;
    public String staticValueColor = "#FFFFFF";
    public String normalColor = "#55FF55";
    public String warningColor = "#FFAA00";
    public String criticalColor = "#FF5555";
    public boolean bold;
    public boolean italic;
    public boolean shadow = true;
    public String font = "minecraft:default";

    public transient int cachedLabelColor;
    public transient int cachedStaticValueColor;
    public transient int cachedNormalColor;
    public transient int cachedWarningColor;
    public transient int cachedCriticalColor;

    public void normalize() {
        if (valueColorMode == null) valueColorMode = ValueColorMode.PERFORMANCE;
        labelColor = valid(labelColor) ? labelColor : "#B0B0B0";
        staticValueColor = valid(staticValueColor) ? staticValueColor : "#FFFFFF";
        normalColor = valid(normalColor) ? normalColor : "#55FF55";
        warningColor = valid(warningColor) ? warningColor : "#FFAA00";
        criticalColor = valid(criticalColor) ? criticalColor : "#FF5555";
        if (font == null || font.isBlank()) font = "minecraft:default";
        cachedLabelColor = color(labelColor, 0xFFB0B0B0);
        cachedStaticValueColor = color(staticValueColor, 0xFFFFFFFF);
        cachedNormalColor = color(normalColor, 0xFF55FF55);
        cachedWarningColor = color(warningColor, 0xFFFFAA00);
        cachedCriticalColor = color(criticalColor, 0xFFFF5555);
    }

    public int labelArgb() { return cachedLabelColor; }
    public int staticValueArgb() { return cachedStaticValueColor; }
    public int normalArgb() { return cachedNormalColor; }
    public int warningArgb() { return cachedWarningColor; }
    public int criticalArgb() { return cachedCriticalColor; }

    public static int color(String value, int fallback) {
        if (value == null) return fallback;
        try {
            return 0xFF000000 | Integer.parseInt(value.replace("#", ""), 16);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static boolean valid(String value) {
        return value != null && value.matches("#[0-9a-fA-F]{6}");
    }
}
