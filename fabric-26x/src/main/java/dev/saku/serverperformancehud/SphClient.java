package dev.saku.serverperformancehud;

import dev.saku.serverperformancehud.bossbar.BossBarManager;
import dev.saku.serverperformancehud.command.CommandMetricsProvider;
import dev.saku.serverperformancehud.config.ConnectionType;
import dev.saku.serverperformancehud.config.ConnectionTypeResolver;
import dev.saku.serverperformancehud.config.DetectionState;
import dev.saku.serverperformancehud.config.HudConfig;
import dev.saku.serverperformancehud.config.HudConfigStore;
import dev.saku.serverperformancehud.config.HudMode;
import dev.saku.serverperformancehud.config.MinecraftTextProvider;
import dev.saku.serverperformancehud.config.ServerMode;
import dev.saku.serverperformancehud.hud.HudRenderer;
import dev.saku.serverperformancehud.hud.HudSlotView;
import dev.saku.serverperformancehud.hud.HudViewCache;
import dev.saku.serverperformancehud.local.LocalMetricsProvider;
import dev.saku.serverperformancehud.metrics.MetricsStore;
import dev.saku.serverperformancehud.platform.ClientCompat;
import dev.saku.serverperformancehud.prediction.PredictionMetricsProvider;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;

/**
 * Runtime owner for config, providers, boss bars and the floating HUD.
 *
 * <p>Lifecycle rules: every provider and every boss bar is reset on world switch, disconnect
 * and config reload. The manager never re-creates a boss bar on a tick when nothing changed.</p>
 */
public final class SphClient {
    private final Minecraft minecraft;
    private final MetricsStore store = new MetricsStore();
    private final MinecraftTextProvider texts = new MinecraftTextProvider();
    private final PredictionMetricsProvider prediction;
    private final CommandMetricsProvider command;
    private final LocalMetricsProvider local;
    private final HudViewCache viewCache;
    private final BossBarManager bossBars;
    private final HudRenderer hud = new HudRenderer();

    private volatile HudConfig config;
    private volatile ConnectionType connectionType = ConnectionType.NONE;
    private volatile ServerMode activeMode = ServerMode.AUTO;
    private volatile DetectionState detectionState = DetectionState.UNKNOWN;
    private volatile boolean probeStarted;
    private long clientTicks;
    private long configGeneration = -1;

    public SphClient(Minecraft minecraft) {
        this.minecraft = minecraft;
        this.prediction = new PredictionMetricsProvider(minecraft, store);
        this.command = new CommandMetricsProvider(minecraft, store);
        this.local = new LocalMetricsProvider(minecraft, store);
        this.viewCache = new HudViewCache(store, texts);
        this.bossBars = new BossBarManager(minecraft);
    }

    public void initialize() {
        this.config = HudConfigStore.load();
        applyConfig(config, false);
        HudConfigStore.addListener(() -> applyConfig(HudConfigStore.current(), true));

        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> onJoin());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> onDisconnect());
        ClientCompat.registerCommands(this::testCommand);
        ClientCompat.registerHud(this::renderHud);

        ServerPerformanceHudClient.LOGGER.info("[SPH] initialized: mode={}, display={}",
                config.serverMode, config.displayMode);
    }

    public HudConfig config() { return config; }

    public DetectionState detectionState() { return detectionState; }

    public MetricsStore store() { return store; }

    private void applyConfig(HudConfig newConfig, boolean reload) {
        this.config = newConfig;
        store.staleAfterMillis(newConfig.staleTimeoutMillis);
        command.configure(newConfig.command, newConfig.commandIntervalSeconds, newConfig.commandTimeoutSeconds);
        configGeneration = HudConfigStore.generation();
        viewCache.invalidate();
        bossBars.invalidate();
        if (reload && minecraft.player != null && connectionType != ConnectionType.NONE) {
            startProvidersForMode();
        }
        if (reload && (!newConfig.enabled || newConfig.displayMode != HudMode.BOSSBAR)) {
            bossBars.removeAll();
        }
    }

    private void tick() {
        clientTicks++;
        if (minecraft.player == null || minecraft.level == null) {
            if (connectionType != ConnectionType.NONE) {
                shutdown();
            }
            return;
        }
        ConnectionType resolved = resolveConnectionType();
        if (resolved != connectionType) {
            switchConnection(resolved);
        }
        if (connectionType == ConnectionType.INTEGRATED) {
            local.tick();
        } else if (connectionType == ConnectionType.REMOTE) {
            command.tick(clientTicks);
            maybeProbe();
        }
        syncBossBars();
    }

    private void maybeProbe() {
        if (!config.enabled || config.serverMode != ServerMode.AUTO || probeStarted) return;
        probeStarted = true;
        detectionState = DetectionState.PROBING;
        ServerPerformanceHudClient.LOGGER.info("[SPH] REMOTE connection; starting capability probe with '{}'", config.command);
        command.probe(success -> minecraft.execute(() -> {
            if (connectionType != ConnectionType.REMOTE) return;
            if (success) {
                activeMode = ServerMode.COMMAND;
                detectionState = DetectionState.COMMAND;
                prediction.stop();
                command.start();
                ServerPerformanceHudClient.LOGGER.info("[SPH] command provider available; switching to COMMAND");
            } else {
                activeMode = ServerMode.PREDICTION;
                detectionState = DetectionState.PREDICTION;
                command.stop();
                prediction.start();
                ServerPerformanceHudClient.LOGGER.info("[SPH] command provider unavailable; switching to PREDICTION");
            }
            viewCache.invalidate();
        }));
    }

    private void switchConnection(ConnectionType type) {
        connectionType = type;
        probeStarted = false;
        stopProviders();
        store.clear();
        bossBars.removeAll();
        viewCache.invalidate();
        if (!config.enabled) return;
        if (type == ConnectionType.INTEGRATED) {
            activeMode = ServerMode.COMMAND;
            detectionState = DetectionState.UNKNOWN;
            local.start();
            ServerPerformanceHudClient.LOGGER.info("[SPH] INTEGRATED connection; using local server metrics");
        } else if (type == ConnectionType.REMOTE) {
            startProvidersForMode();
            ServerPerformanceHudClient.LOGGER.info("[SPH] REMOTE connection; server mode {}", config.serverMode);
        }
    }

    private void startProvidersForMode() {
        stopProviders();
        probeStarted = false;
        if (!config.enabled) return;
        if (connectionType == ConnectionType.INTEGRATED) {
            activeMode = ServerMode.COMMAND;
            detectionState = DetectionState.UNKNOWN;
            local.start();
            return;
        }
        if (connectionType != ConnectionType.REMOTE) return;
        switch (config.serverMode) {
            case COMMAND -> {
                activeMode = ServerMode.COMMAND;
                detectionState = DetectionState.COMMAND;
                command.start();
            }
            case PREDICTION -> {
                activeMode = ServerMode.PREDICTION;
                detectionState = DetectionState.PREDICTION;
                prediction.start();
            }
            case AUTO -> {
                // Predict while probing so the HUD has data immediately; the probe can promote it.
                activeMode = ServerMode.PREDICTION;
                detectionState = DetectionState.UNKNOWN;
                prediction.start();
            }
        }
    }

    private void onJoin() {
        connectionType = ConnectionType.NONE;
        probeStarted = false;
        stopProviders();
        store.clear();
        bossBars.removeAll();
        viewCache.invalidate();
    }

    private void onDisconnect() {
        shutdown();
    }

    private void shutdown() {
        connectionType = ConnectionType.NONE;
        probeStarted = false;
        activeMode = config != null ? config.serverMode : ServerMode.AUTO;
        detectionState = DetectionState.UNKNOWN;
        stopProviders();
        store.disconnect();
        bossBars.removeAll();
        viewCache.invalidate();
    }

    private void stopProviders() {
        command.stop();
        prediction.stop();
        local.stop();
    }

    private void syncBossBars() {
        long now = System.currentTimeMillis();
        HudSlotView[] views = viewCache.views(config, now, ping(), configGeneration);
        bossBars.sync(config, views);
    }

    private void renderHud(GuiGraphicsExtractor graphics) {
        if (config == null || !config.enabled || config.displayMode != HudMode.FLOATING) return;
        long now = System.currentTimeMillis();
        HudSlotView[] views = viewCache.views(config, now, ping(), configGeneration);
        hud.render(graphics, config, views, bossBars.vanillaBarCount());
    }

    public void onServerTimePacket() {
        if (config == null || !config.enabled) return;
        if (connectionType != ConnectionType.REMOTE || activeMode != ServerMode.PREDICTION) return;
        LocalPlayer player = minecraft.player;
        if (minecraft.level == null || player == null) return;
        prediction.onServerTimePacket(System.nanoTime(),
                minecraft.level.dimension().identifier().toString(),
                player.blockPosition().getX(), player.blockPosition().getY(), player.blockPosition().getZ());
    }

    public boolean onSystemMessage(String message) {
        if (config == null || connectionType != ConnectionType.REMOTE) return false;
        return command.acceptSystemMessage(message, System.currentTimeMillis());
    }

    public void testCommand() {
        if (connectionType == ConnectionType.REMOTE) {
            command.testCommand();
        }
    }

    private Integer ping() {
        if (minecraft.player == null || minecraft.getConnection() == null) return null;
        PlayerInfo info = minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
        return info == null ? null : Math.max(0, info.getLatency());
    }

    private ConnectionType resolveConnectionType() {
        if (minecraft.getConnection() == null) return ConnectionType.NONE;
        return ConnectionTypeResolver.resolve(minecraft.hasSingleplayerServer(),
                minecraft.getSingleplayerServer() != null);
    }
}
