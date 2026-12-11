package dev.saku.serverperformancehud.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Draws separately styled label/value components as one centered text row. */
public final class HudTextRenderer {
    private final HudTextLayout layout = new HudTextLayout();

    public int width(Font font, List<HudTextComponent> components) {
        return layout.width(font, components);
    }

    public void render(GuiGraphics graphics, List<HudTextComponent> components, int x, int y, Font font) {
        int cursor = x;
        Component separator = Component.literal(": ");
        for (HudTextComponent component : components) {
            Component label = component.label();
            Component value = component.value();
            graphics.drawString(font, label, cursor, y, component.labelColor(), component.shadow());
            cursor += font.width(label);
            graphics.drawString(font, separator, cursor, y, component.labelColor(), component.shadow());
            cursor += font.width(separator);
            graphics.drawString(font, value, cursor, y, component.valueColor(), component.shadow());
            cursor += font.width(value) + HudTextLayout.SPACING;
        }
    }
}
