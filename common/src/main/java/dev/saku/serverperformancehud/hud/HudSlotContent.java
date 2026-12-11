package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudSlotConfig;

import java.util.List;

/**
 * Pre-formatted content of one HUD slot. It is rebuilt only when metrics, config or language
 * changes, never per frame.
 */
public record HudSlotContent(HudSlotConfig slot, List<HudLine> lines,
                             PerformanceStatusCalculator.Status status, double progress) {
    public HudSlotContent {
        lines = List.copyOf(lines);
    }

    public boolean isEmpty() { return lines.isEmpty(); }
}
