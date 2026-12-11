package dev.saku.serverperformancehud.config;

import dev.saku.serverperformancehud.ServerPerformanceHudClient;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Platform entry point for the shared config repository. Screens talk to this class, while
 * the runtime listens for {@link #addListener(Runnable)} to apply changes immediately.
 */
public final class HudConfigStore {
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static HudConfigRepository repository;
    private static HudConfig current;
    private static long generation;

    private HudConfigStore() { }

    public static HudConfig load() {
        if (current != null) return current;
        repository = new HudConfigRepository(path(), message -> ServerPerformanceHudClient.LOGGER.warn("[SPH] {}", message));
        HudConfigRepository.LoadResult result = repository.load();
        current = result.config();
        for (String note : new ArrayList<>(result.notes())) {
            ServerPerformanceHudClient.LOGGER.info("[SPH] config: {}", note);
        }
        generation++;
        return current;
    }

    public static void save(HudConfig config) {
        config.normalize();
        current = config;
        repository().save(config);
        generation++;
        for (Runnable listener : LISTENERS) {
            try {
                listener.run();
            } catch (RuntimeException error) {
                ServerPerformanceHudClient.LOGGER.warn("[SPH] config listener failed", error);
            }
        }
    }

    public static void addListener(Runnable listener) {
        LISTENERS.add(listener);
    }

    public static long generation() { return generation; }

    public static HudConfig current() {
        return current != null ? current : load();
    }

    private static HudConfigRepository repository() {
        if (repository == null) {
            repository = new HudConfigRepository(path(), message -> ServerPerformanceHudClient.LOGGER.warn("[SPH] {}", message));
        }
        return repository;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("server-performance-hud.json");
    }
}
