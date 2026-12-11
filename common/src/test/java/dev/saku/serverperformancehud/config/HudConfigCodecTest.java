package dev.saku.serverperformancehud.config;

import com.google.gson.JsonParseException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudConfigCodecTest {
    @Test
    void roundTripKeepsEveryFieldName() {
        HudConfig config = new HudConfig();
        config.enabled = false;
        config.serverMode = ServerMode.COMMAND;
        config.displayMode = HudMode.FLOATING;
        config.command = "/tps region";
        config.commandIntervalSeconds = 7;
        config.staleTimeoutMillis = 9_000;
        config.slots[2].enabled = true;
        config.slots[2].position = HudPosition.BOTTOM_RIGHT;
        config.slots[2].fields.clear();
        config.slots[2].fields.add(HudField.TPS);
        config.slots[2].fields.add(HudField.PING);
        config.slots[2].bar.staticColor = "PURPLE";
        config.slots[2].styleFor(HudField.PING).criticalColor = "#123456";
        config.normalize();

        String json = HudConfigCodec.encode(config);
        HudConfigCodec.Decoded decoded = HudConfigCodec.decode(json);

        assertFalse(decoded.migrated());
        assertEquals(false, decoded.config().enabled);
        assertEquals(ServerMode.COMMAND, decoded.config().serverMode);
        assertEquals(HudMode.FLOATING, decoded.config().displayMode);
        assertEquals(7, decoded.config().commandIntervalSeconds);
        assertEquals(9_000, decoded.config().staleTimeoutMillis);
        assertEquals(HudPosition.BOTTOM_RIGHT, decoded.config().slots[2].position);
        assertEquals("PURPLE", decoded.config().slots[2].bar.staticColor);
        assertEquals("#123456", decoded.config().slots[2].styleFor(HudField.PING).criticalColor);
        assertEquals(HudConfig.CURRENT_CONFIG_VERSION, decoded.config().configVersion);
    }

    @Test
    void migratesLegacyConfigWithoutServerMode() {
        String legacy = """
                {
                  "enabled": true,
                  "dataSource": "COMMAND",
                  "displayMode": "BOSSBAR",
                  "command": "/tps region",
                  "commandIntervalSeconds": 5,
                  "commandTimeoutSeconds": 3,
                  "period": "15s",
                  "staleTimeoutMillis": 12000,
                  "spacing": 6,
                  "xOffset": 0,
                  "yOffset": 0,
                  "text": {"color": "WHITE", "customHex": "#FFFFFF", "shadow": true},
                  "slots": [
                    {"enabled": true, "style": "PERFORMANCE_BARS", "position": "TOP_CENTER",
                     "scale": 1.0, "xOffset": 0, "yOffset": 0, "period": "15s",
                     "showSource": true, "showStale": true, "fields": ["TPS", "MSPT"]}
                  ]
                }
                """;
        HudConfigCodec.Decoded decoded = HudConfigCodec.decode(legacy);
        assertTrue(decoded.migrated());
        assertEquals(ServerMode.COMMAND, decoded.config().serverMode);
        assertEquals(HudConfig.CURRENT_CONFIG_VERSION, decoded.config().configVersion);
        assertEquals(5, decoded.config().slots.length);
        assertTrue(decoded.config().slots[0].enabled);
        assertNotNull(decoded.config().slots[1]);
        assertFalse(decoded.config().slots[1].enabled);
    }

    @Test
    void migratesPredictionDataSourceToPredictionMode() {
        HudConfigCodec.Decoded decoded = HudConfigCodec.decode(
                "{\"enabled\": true, \"dataSource\": \"PREDICTION\"}");
        assertEquals(ServerMode.PREDICTION, decoded.config().serverMode);
    }

    @Test
    void defaultsAreSafeForMissingFields() {
        HudConfigCodec.Decoded decoded = HudConfigCodec.decode("{}");
        assertEquals(ServerMode.AUTO, decoded.config().serverMode);
        assertEquals(HudMode.BOSSBAR, decoded.config().displayMode);
        assertEquals("/tps region", decoded.config().command);
        assertEquals(5, decoded.config().slots.length);
        assertEquals(18.0, decoded.config().slots[0].thresholds.warningTps, 1e-9);
    }

    @Test
    void rejectsInvalidDocuments() {
        assertThrows(JsonParseException.class, () -> HudConfigCodec.decode("{not json"));
        assertThrows(JsonParseException.class, () -> HudConfigCodec.decode("[]"));
        assertThrows(JsonParseException.class, () -> HudConfigCodec.decode("   "));
    }

    @Test
    void normalizesInvalidValues() {
        HudConfig config = new HudConfig();
        config.command = "tps region";
        config.commandIntervalSeconds = -4;
        config.slots[0].fields.clear();
        config.slots[0].fields.add(HudField.TPS);
        config.slots[0].scale = 99;
        config.slots[0].thresholds.warningTps = 30;
        config.slots[0].thresholds.criticalTps = 40;
        config.normalize();
        assertEquals("/tps region", config.command);
        assertEquals(1, config.commandIntervalSeconds);
        assertEquals(3.0, config.slots[0].scale, 1e-9);
        assertTrue(config.slots[0].thresholds.criticalTps <= config.slots[0].thresholds.warningTps);
        assertTrue(config.slots[0].fields.size() <= HudSlotConfig.MAX_FIELDS);
    }
}
