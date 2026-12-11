package dev.saku.serverperformancehud.platform;

import dev.saku.serverperformancehud.ServerPerformanceHudClient;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

/** Minecraft 26.1.x adapter: the HUD class and screen setter still live on different types. */
public final class ClientCompat {
    public static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(ServerPerformanceHudClient.MOD_ID, "hud");

    private ClientCompat() { }

    public static void setScreen(Minecraft minecraft, Screen screen) {
        minecraft.setScreen(screen);
    }

    public static BossHealthOverlay bossOverlay(Minecraft minecraft) {
        return minecraft.gui.getBossOverlay();
    }

    public static void registerHud(Consumer<GuiGraphicsExtractor> render) {
        HudElementRegistry.addLast(HUD_ID, (graphics, tickCounter) -> render.accept(graphics));
    }

    /** Version-specific GUI pipeline used for cropped boss bar sprites. */
    public static void blitSprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y,
                                  int drawWidth, int spriteWidth, int spriteHeight) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, spriteWidth, spriteHeight,
                0, 0, x, y, drawWidth, spriteHeight);
    }

    public static void registerCommands(Runnable testAction) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("sph")
                        .then(ClientCommands.literal("test").executes(context -> {
                            testAction.run();
                            return 1;
                        }))));
    }
}
