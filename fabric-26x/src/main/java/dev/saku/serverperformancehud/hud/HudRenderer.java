package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudConfig;
import dev.saku.serverperformancehud.config.HudMode;
import dev.saku.serverperformancehud.config.HudSlotConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom floating HUD renderer. Native boss bar mode is handled by the boss bar manager,
 * so this class never double-draws when the native mode is selected.
 */
public final class HudRenderer {
    private final HudTextRenderer textRenderer = new HudTextRenderer();
    private final BossBarStyleRenderer bars = new BossBarStyleRenderer();

    public void render(GuiGraphicsExtractor graphics, HudConfig config, HudSlotView[] views, int vanillaBossBars) {
        if (!config.enabled || config.displayMode != HudMode.FLOATING || views == null) return;
        Font font = Minecraft.getInstance().font;

        List<HudLayout.Request> requests = new ArrayList<>(views.length);
        List<HudSlotView> ordered = new ArrayList<>(views.length);
        for (HudSlotView view : views) {
            if (view == null || view.isEmpty()) continue;
            int textWidth = textRenderer.width(font, view.components());
            boolean customBar = view.customBar();
            int width = customBar ? Math.max(textWidth, BossBarStyleRenderer.BAR_WIDTH) : textWidth;
            if (width <= 0) continue;
            HudSlotConfig slot = view.slot();
            requests.add(new HudLayout.Request(ordered.size(), slot.position, slot.scale,
                    slot.xOffset, slot.yOffset, width, view.height()));
            ordered.add(view);
        }
        if (ordered.isEmpty()) return;

        HudLayout.Placement[] placements = HudLayout.place(graphics.guiWidth(), graphics.guiHeight(),
                requests, vanillaBossBars, config.spacing, config.xOffset, config.yOffset);

        for (int i = 0; i < ordered.size(); i++) {
            HudSlotView view = ordered.get(i);
            HudLayout.Placement placement = placements[i];
            if (placement == null) continue;
            HudSlotConfig slot = view.slot();
            int textWidth = textRenderer.width(font, view.components());
            int textX = view.customBar() ? Math.max(0, (BossBarStyleRenderer.BAR_WIDTH - textWidth) / 2) : 0;

            graphics.pose().pushMatrix();
            graphics.pose().translate(placement.x(), placement.y());
            graphics.pose().scale((float) slot.scale);
            textRenderer.render(graphics, view.components(), textX, 0, font);
            if (view.customBar()) {
                bars.render(graphics, 0, 12,
                        new PerformanceStatusCalculator.Result(view.content().status(), view.content().progress()),
                        slot.bar);
            }
            graphics.pose().popMatrix();
        }
    }
}
