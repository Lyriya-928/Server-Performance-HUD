package dev.saku.serverperformancehud.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.saku.serverperformancehud.metrics.DataSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure JSON codec and migration pipeline for {@link HudConfig}.
 *
 * <p>The format deliberately keeps every field name used by 0.3.0 and only adds new fields
 * with safe defaults. Old configs are migrated in place and re-saved in the canonical shape.</p>
 */
public final class HudConfigCodec {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private HudConfigCodec() { }

    public record Decoded(HudConfig config, boolean migrated, List<String> notes) { }

    public static Decoded decode(String json) {
        if (json == null || json.isBlank()) {
            throw new JsonParseException("empty config");
        }
        JsonElement parsed = JsonParser.parseString(json);
        if (!parsed.isJsonObject()) {
            throw new JsonParseException("config root is not a JSON object");
        }
        JsonObject root = parsed.getAsJsonObject();
        HudConfig config = GSON.fromJson(root, HudConfig.class);
        if (config == null) {
            throw new JsonParseException("config decoded to null");
        }
        List<String> notes = new ArrayList<>();
        boolean migrated = migrate(root, config, notes);
        config.normalize();
        if (config.configVersion < HudConfig.CURRENT_CONFIG_VERSION) {
            config.configVersion = HudConfig.CURRENT_CONFIG_VERSION;
            migrated = true;
        }
        return new Decoded(config, migrated, notes);
    }

    public static String encode(HudConfig config) {
        config.normalize();
        return GSON.toJson(config);
    }

    private static boolean migrate(JsonObject root, HudConfig config, List<String> notes) {
        boolean migrated = false;
        int version = root.has("configVersion") && root.get("configVersion").isJsonPrimitive()
                ? root.get("configVersion").getAsInt() : 0;
        if (version < 2) {
            // 0.3.0 had no explicit configVersion and derived the provider from dataSource.
            if (!root.has("serverMode")) {
                if (root.has("dataSource")) {
                    DataSource source = config.dataSource;
                    config.serverMode = source == DataSource.PREDICTION ? ServerMode.PREDICTION : ServerMode.COMMAND;
                    notes.add("derived serverMode=" + config.serverMode + " from legacy dataSource");
                } else {
                    config.serverMode = ServerMode.AUTO;
                    notes.add("defaulted serverMode=AUTO for legacy config");
                }
            }
            if (!root.has("displayMode")) {
                config.displayMode = HudMode.BOSSBAR;
            }
            migrated = true;
        }
        if (version < HudConfig.CURRENT_CONFIG_VERSION && migrated) {
            notes.add("config migrated from version " + version + " to " + HudConfig.CURRENT_CONFIG_VERSION);
        }
        return migrated;
    }
}
