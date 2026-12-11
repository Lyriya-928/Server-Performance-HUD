package dev.saku.serverperformancehud.config;

public final class HudBarConfig {
    public BarColorMode mode = BarColorMode.PERFORMANCE;
    public String staticColor = "GREEN";
    public String normalColor = "GREEN";
    public String warningColor = "YELLOW";
    public String criticalColor = "RED";

    public void normalize() {
        if (mode == null) mode = BarColorMode.PERFORMANCE;
        staticColor = BarColor.parse(staticColor, BarColor.GREEN).serializedName();
        normalColor = BarColor.parse(normalColor, BarColor.GREEN).serializedName();
        warningColor = BarColor.parse(warningColor, BarColor.YELLOW).serializedName();
        criticalColor = BarColor.parse(criticalColor, BarColor.RED).serializedName();
    }

    public BarColor staticBarColor() { return BarColor.parse(staticColor, BarColor.GREEN); }
    public BarColor normalBarColor() { return BarColor.parse(normalColor, BarColor.GREEN); }
    public BarColor warningBarColor() { return BarColor.parse(warningColor, BarColor.YELLOW); }
    public BarColor criticalBarColor() { return BarColor.parse(criticalColor, BarColor.RED); }
}
