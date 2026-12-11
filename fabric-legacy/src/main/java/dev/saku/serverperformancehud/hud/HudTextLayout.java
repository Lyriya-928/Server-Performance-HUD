package dev.saku.serverperformancehud.hud;

import net.minecraft.client.gui.Font;

import java.util.List;

/** Measures cached HUD components; no allocation happens here. */
public final class HudTextLayout {
    public static final int SPACING = 8;
    public static final int LINE_HEIGHT = 9;

    public int width(Font font, List<HudTextComponent> components) {
        int width = 0;
        for (HudTextComponent component : components) {
            width += font.width(component.label()) + font.width(": ") + font.width(component.value()) + SPACING;
        }
        return Math.max(0, width - (components.isEmpty() ? 0 : SPACING));
    }
}
