package dev.saku.serverperformancehud.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * File-backed config storage with corruption recovery.
 *
 * <p>A config that fails to parse is never silently replaced: the original bytes are first
 * copied to a timestamped {@code .broken-*} file, then a fresh default config is written.
 * Successful loads that required migration are re-saved in canonical form.</p>
 */
public final class HudConfigRepository {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    public record LoadResult(HudConfig config, boolean created, boolean recovered, boolean migrated,
                             List<String> notes) { }

    private final Path file;
    private final Consumer<String> logger;

    public HudConfigRepository(Path file, Consumer<String> logger) {
        this.file = file;
        this.logger = logger == null ? ignored -> { } : logger;
    }

    public Path file() { return file; }

    public LoadResult load() {
        List<String> notes = new ArrayList<>();
        if (!Files.exists(file)) {
            HudConfig config = new HudConfig();
            config.normalize();
            save(config);
            logger.accept("No config found at " + file + "; created defaults.");
            return new LoadResult(config, true, false, false, notes);
        }
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException error) {
            logger.accept("Failed to read config " + file + ": " + error.getMessage());
            return new LoadResult(defaults(), false, true, false, List.of("read failure"));
        }
        try {
            HudConfigCodec.Decoded decoded = HudConfigCodec.decode(text);
            notes.addAll(decoded.notes());
            if (decoded.migrated()) {
                backup("migrated");
                save(decoded.config());
                logger.accept("Config migrated to version " + decoded.config().configVersion + ": " + decoded.notes());
            }
            return new LoadResult(decoded.config(), false, false, decoded.migrated(), notes);
        } catch (RuntimeException error) {
            Path broken = backup("broken");
            logger.accept("Config at " + file + " is invalid (" + rootMessage(error) + "); "
                    + "original preserved at " + broken + " and defaults will be written.");
            notes.add("recovered from invalid config: " + rootMessage(error));
            HudConfig config = defaults();
            save(config);
            return new LoadResult(config, false, true, false, notes);
        }
    }

    public void save(HudConfig config) {
        config.normalize();
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, HudConfigCodec.encode(config), StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException error) {
            logger.accept("Failed to save config " + file + ": " + error.getMessage());
        }
    }

    private HudConfig defaults() {
        HudConfig config = new HudConfig();
        config.normalize();
        return config;
    }

    private Path backup(String reason) {
        String name = file.getFileName() + "." + reason + "-" + LocalDateTime.now().format(STAMP);
        Path target = file.resolveSibling(name);
        try {
            Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (IOException error) {
            logger.accept("Failed to back up config to " + target + ": " + error.getMessage());
            return target;
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null ? current.getClass().getSimpleName() : message;
    }
}
