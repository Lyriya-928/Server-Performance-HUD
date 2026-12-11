package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.BarColor;
import dev.saku.serverperformancehud.config.BarColorMode;
import dev.saku.serverperformancehud.config.HudBarConfig;
import dev.saku.serverperformancehud.platform.ClientCompat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.BossEvent;

/** Renders the optional custom bar used by the floating HUD with vanilla boss bar sprites. */
public final class BossBarStyleRenderer {
    public static final int BAR_WIDTH = 182;
    public static final int BAR_HEIGHT = 5;
    private static final Identifier[] BACKGROUNDS = {
            sprite("boss_bar/pink_background"), sprite("boss_bar/blue_background"),
            sprite("boss_bar/red_background"), sprite("boss_bar/green_background"),
            sprite("boss_bar/yellow_background"), sprite("boss_bar/purple_background"),
            sprite("boss_bar/white_background")
    };
    private static final Identifier[] PROGRESS = {
            sprite("boss_bar/pink_progress"), sprite("boss_bar/blue_progress"),
            sprite("boss_bar/red_progress"), sprite("boss_bar/green_progress"),
            sprite("boss_bar/yellow_progress"), sprite("boss_bar/purple_progress"),
            sprite("boss_bar/white_progress")
    };
    private static final Identifier NOTCHED_BACKGROUND = sprite("boss_bar/notched_10_background");
    private static final Identifier NOTCHED_PROGRESS = sprite("boss_bar/notched_10_progress");

    public void render(GuiGraphicsExtractor graphics, int x, int y, PerformanceStatusCalculator.Result result, HudBarConfig bar) {
        BarColor color = resolveColor(result.status(), bar);
        int index = color.ordinal();
        int fillWidth = (int) Math.round(BAR_WIDTH * Math.max(0.0, Math.min(1.0, result.progress())));
        blit(graphics, BACKGROUNDS[index], x, y, BAR_WIDTH);
        blit(graphics, NOTCHED_BACKGROUND, x, y, BAR_WIDTH);
        if (fillWidth > 0) {
            blit(graphics, PROGRESS[index], x, y, fillWidth);
            blit(graphics, NOTCHED_PROGRESS, x, y, fillWidth);
        }
    }

    public static BarColor resolveColor(PerformanceStatusCalculator.Status status, HudBarConfig bar) {
        return switch (bar.mode) {
            case STATIC -> bar.staticBarColor();
            case CUSTOM_PERFORMANCE -> switch (status) {
                case NORMAL -> bar.normalBarColor();
                case WARNING -> bar.warningBarColor();
                case CRITICAL -> bar.criticalBarColor();
                case UNKNOWN -> bar.staticBarColor();
            };
            case PERFORMANCE -> switch (status) {
                case NORMAL -> BarColor.GREEN;
                case WARNING -> BarColor.YELLOW;
                case CRITICAL -> BarColor.RED;
                case UNKNOWN -> BarColor.WHITE;
            };
        };
    }

    public static BossEvent.BossBarColor toMinecraft(BarColor color) {
        return switch (color) {
            case PINK -> BossEvent.BossBarColor.PINK;
            case BLUE -> BossEvent.BossBarColor.BLUE;
            case RED -> BossEvent.BossBarColor.RED;
            case GREEN -> BossEvent.BossBarColor.GREEN;
            case YELLOW -> BossEvent.BossBarColor.YELLOW;
            case PURPLE -> BossEvent.BossBarColor.PURPLE;
            case WHITE -> BossEvent.BossBarColor.WHITE;
        };
    }

    private static void blit(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int width) {
        ClientCompat.blitSprite(graphics, sprite, x, y, width, BAR_WIDTH, BAR_HEIGHT);
    }

    private static Identifier sprite(String path) { return Identifier.withDefaultNamespace(path); }
}
