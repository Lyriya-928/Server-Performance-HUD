package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudField;

/**
 * One rendered field of a HUD slot.
 *
 * <p>{@code field == null} marks a synthetic status line rather than a metric.</p>
 */
public record HudLine(HudField field, String label, String value, PerformanceStatusCalculator.Status status) {
    public boolean isStatusLine() { return field == null; }
}
