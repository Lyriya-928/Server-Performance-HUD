package dev.saku.serverperformancehud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;

/**
 * Static verification that every Mixin target (class, method, field) exists in this exact
 * Minecraft version. Runs as part of {@code check} for each variant.
 */
public final class MixinTargetSelfTest {
    private MixinTargetSelfTest() { }

    public static void main(String[] args) throws Exception {
        expectMethod(ClientPacketListener.class, "handleSetTime", ClientboundSetTimePacket.class);
        expectMethod(ClientPacketListener.class, "handleSystemChat", ClientboundSystemChatPacket.class);
        expectField(BossHealthOverlay.class, "events");
        expectMethod(BossHealthOverlay.class, "update", ClientboundBossEventPacket.class);
        expectField(Minecraft.class, "gui");
        expectMethod(GuiGraphicsExtractor.class, "text");
        expectMethod(GuiGraphicsExtractor.class, "centeredText");
        expectMethod(GuiGraphicsExtractor.class, "blitSprite");
        expectMethod(GuiGraphicsExtractor.class, "guiWidth");
        expectMethod(GuiGraphicsExtractor.class, "guiHeight");
        System.out.println("MixinTargetSelfTest: OK");
    }

    private static void expectMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            owner.getDeclaredMethod(name, parameters);
        } catch (NoSuchMethodException error) {
            throw new AssertionError("Missing Mixin target " + owner.getName() + "#" + name, error);
        }
    }

    private static void expectMethod(Class<?> owner, String name) {
        for (java.lang.reflect.Method method : owner.getDeclaredMethods()) {
            if (method.getName().equals(name)) return;
        }
        throw new AssertionError("Missing method " + owner.getName() + "#" + name);
    }

    private static void expectField(Class<?> owner, String name) {
        try {
            owner.getDeclaredField(name);
        } catch (NoSuchFieldException error) {
            throw new AssertionError("Missing field " + owner.getName() + "#" + name, error);
        }
    }
}
