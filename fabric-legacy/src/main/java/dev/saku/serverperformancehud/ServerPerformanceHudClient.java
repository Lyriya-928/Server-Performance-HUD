package dev.saku.serverperformancehud;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ServerPerformanceHudClient implements ClientModInitializer {
    public static final String MOD_ID = "server-performance-hud";
    public static final Logger LOGGER = LoggerFactory.getLogger("ServerPerformanceHud");

    private static SphClient runtime;

    @Override
    public void onInitializeClient() {
        runtime = new SphClient(Minecraft.getInstance());
        runtime.initialize();
    }

    public static SphClient runtime() { return runtime; }

    public static void onServerTimePacket() {
        SphClient current = runtime;
        if (current != null) current.onServerTimePacket();
    }

    public static boolean onSystemMessage(String message) {
        SphClient current = runtime;
        return current != null && current.onSystemMessage(message);
    }
}
