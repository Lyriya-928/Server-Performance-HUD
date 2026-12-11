package dev.saku.serverperformancehud.platform;

import dev.saku.serverperformancehud.ServerPerformanceHudClient;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

/** Minecraft 26.4.x adapter: HudElement lost its DeltaTracker parameter in this version. */
public final class ClientCompat {
    public static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(ServerPerformanceHudClient.MOD_ID, "hud");

    private ClientCompat() { }

    public static void setScreen(Minecraft minecraft, Screen screen) {
        minecraft.gui.setScreen(screen);
    }

    public static BossHealthOverlay bossOverlay(Minecraft minecraft) {
        return minecraft.gui.hud.getBossOverlay();
    }

    public static void registerHud(Consumer<GuiGraphicsExtractor> render) {
        HudElementRegistry.addLast(HUD_ID, graphics -> render.accept(graphics));
    }

    /** 26.4 replaced the raw render pipeline with the GUI pipeline wrapper. */
    public static void blitSprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y,
                                  int drawWidth, int spriteWidth, int spriteHeight) {
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite, spriteWidth, spriteHeight,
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
