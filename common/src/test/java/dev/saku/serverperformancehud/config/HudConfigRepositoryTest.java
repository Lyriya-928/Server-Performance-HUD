package dev.saku.serverperformancehud.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudConfigRepositoryTest {
    @TempDir
    Path directory;

    @Test
    void createsDefaultsWhenMissing() {
        List<String> logs = new ArrayList<>();
        HudConfigRepository repository = new HudConfigRepository(directory.resolve("config.json"), logs::add);
        HudConfigRepository.LoadResult result = repository.load();
        assertTrue(result.created());
        assertTrue(Files.exists(repository.file()));
        assertFalse(logs.isEmpty());
        assertNotNull(HudConfigCodec.decode(read(repository.file())));
    }

    @Test
    void preservesBrokenConfigAndRecovers() throws IOException {
        Path file = directory.resolve("config.json");
        Files.writeString(file, "{ definitely broken");
        HudConfigRepository repository = new HudConfigRepository(file, message -> { });

        HudConfigRepository.LoadResult result = repository.load();

        assertTrue(result.recovered());
        try (var stream = Files.list(directory)) {
            List<Path> backups = stream.filter(path -> path.getFileName().toString().contains(".broken-")).toList();
            assertEquals(1, backups.size());
            assertEquals("{ definitely broken", Files.readString(backups.get(0)));
        }
        // The live file must be rewritten as valid defaults, never left corrupted.
        assertNotNull(HudConfigCodec.decode(read(file)));
    }

    @Test
    void reSavesMigratedConfigAndKeepsBackup() throws IOException {
        Path file = directory.resolve("config.json");
        Files.writeString(file, "{\"dataSource\": \"PREDICTION\", \"enabled\": true}");
        HudConfigRepository repository = new HudConfigRepository(file, message -> { });

        HudConfigRepository.LoadResult result = repository.load();

        assertTrue(result.migrated());
        assertEquals(ServerMode.PREDICTION, result.config().serverMode);
        boolean backupExists;
        try (var stream = Files.list(directory)) {
            backupExists = stream.anyMatch(path -> path.getFileName().toString().contains(".migrated-"));
        }
        assertTrue(backupExists);
    }

    @Test
    void savesAtomicallyAndReloads() {
        Path file = directory.resolve("config.json");
        HudConfigRepository repository = new HudConfigRepository(file, message -> { });
        HudConfig config = new HudConfig();
        config.enabled = false;
        repository.save(config);

        HudConfigRepository.LoadResult result = repository.load();
        assertFalse(result.config().enabled);
        assertTrue(result.notes().isEmpty());
    }

    private static String read(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException error) {
            throw new AssertionError(error);
        }
    }
}
