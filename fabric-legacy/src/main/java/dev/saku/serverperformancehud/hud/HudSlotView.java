package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudSlotConfig;
import dev.saku.serverperformancehud.config.HudStyle;
import dev.saku.serverperformancehud.config.HudTextStyle;
import dev.saku.serverperformancehud.config.ValueColorMode;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/** Cached, render-ready form of one HUD slot (text components plus the native boss bar title). */
public record HudSlotView(int index, HudSlotConfig slot, HudSlotContent content,
                          List<HudTextComponent> components, Component bossBarTitle, boolean customBar) {
    public HudSlotView {
        components = List.copyOf(components);
    }

    public boolean isEmpty() { return content.isEmpty(); }

    public int height() { return HudTextLayout.LINE_HEIGHT + (customBar ? 8 : 0); }

    public static HudSlotView empty(int index, HudSlotConfig slot) {
        return new HudSlotView(index, slot,
                new HudSlotContent(slot, List.of(), PerformanceStatusCalculator.Status.UNKNOWN, 0.0),
                List.of(), Component.empty(), false);
    }

    public static HudSlotView build(int index, HudSlotConfig slot, HudSlotContent content) {
        boolean customBar = slot.style == HudStyle.PERFORMANCE_BARS;
        List<HudTextComponent> components = new ArrayList<>(content.lines().size());
        MutableComponent title = Component.empty();
        boolean first = true;
        for (HudLine line : content.lines()) {
            HudTextStyle style = line.field() == null ? null : slot.styleFor(line.field());
            int labelColor = style == null ? 0xFFB0B0B0 : style.labelArgb();
            int valueColor = valueColor(style, line.status());
            boolean bold = style != null && style.bold;
            boolean italic = style != null && style.italic;
            boolean shadow = style == null || style.shadow;

            Component label = line.field() == null
                    ? Component.literal(line.label())
                    : Component.translatable(line.field().translationKey());
            label = label.copy().withStyle(styleSpec -> styleSpec
                    .withColor(labelColor).withBold(bold).withItalic(italic));
            Component value = Component.literal(line.value()).copy().withStyle(styleSpec -> styleSpec
                    .withColor(valueColor).withBold(bold).withItalic(italic));

            components.add(new HudTextComponent(label, value, labelColor, valueColor, shadow));
            if (!first) title.append(Component.literal("  "));
            title.append(label);
            title.append(Component.literal(": "));
            title.append(value);
            first = false;
        }
        return new HudSlotView(index, slot, content, components, title, customBar);
    }

    private static int valueColor(HudTextStyle style, PerformanceStatusCalculator.Status status) {
        if (style != null && style.valueColorMode == ValueColorMode.STATIC) {
            return style.staticValueArgb();
        }
        int normal = style == null ? 0xFF55FF55 : style.normalArgb();
        int warning = style == null ? 0xFFFFAA00 : style.warningArgb();
        int critical = style == null ? 0xFFFF5555 : style.criticalArgb();
        return switch (status) {
            case NORMAL -> normal;
            case WARNING -> warning;
            case CRITICAL -> critical;
            case UNKNOWN -> 0xFFAAAAAA;
        };
    }
}
