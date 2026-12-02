package town.lampas.haruhi.client.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import town.lampas.haruhi.client.dialogue.DialogueClientConfig;

class IndicatorConfigTest {

    @Test
    void defaultsMatchExpectedShippedValues() {
        IndicatorConfig config = IndicatorConfig.DEFAULT;
        assertTrue(config.crosshairPrompt());
        assertTrue(config.proximityGlyph());
        assertFalse(config.ambientGlints());
        assertTrue(config.goldBlockOutline());
        assertTrue(config.xaeroNpcMarkers());
        assertEquals(NpcNameplateMode.PROXIMITY, config.npcNameplates());
        assertTrue(config.npcNameplateSubtitle());
        assertEquals(16.0, config.npcNameplateRange());
        assertTrue(config.npcNameplateLineOfSight());
    }

    @Test
    void partialConfigWithOnlyTextSpeedKeepsIndicatorDefaults() {
        assertEquals(IndicatorConfig.DEFAULT, IndicatorConfig.parse("{\"text_speed\": 40}"));
        assertEquals(IndicatorConfig.DEFAULT, IndicatorConfig.parse("{}"));
    }

    @Test
    void readsExplicitBooleanSettings() {
        IndicatorConfig parsed = IndicatorConfig.parse("""
                {
                  "text_speed": 25,
                  "crosshair_prompt": false,
                  "proximity_glyph": false,
                  "ambient_glints": true,
                  "gold_block_outline": false,
                  "xaero_npc_markers": false
                }
                """);
        assertEquals(
                new IndicatorConfig(
                        false,
                        false,
                        true,
                        false,
                        false,
                        NpcNameplateMode.PROXIMITY,
                        true,
                        16.0,
                        true),
                parsed);
    }

    @Test
    void readsExplicitNameplateSettings() {
        for (NpcNameplateMode mode : NpcNameplateMode.values()) {
            IndicatorConfig parsed = IndicatorConfig.parse("""
                    {
                      "npc_nameplates": "%s",
                      "npc_nameplate_subtitle": false,
                      "npc_nameplate_range": 24.5,
                      "npc_nameplate_line_of_sight": false
                    }
                    """.formatted(mode.jsonName()));
            assertEquals(mode, parsed.npcNameplates());
            assertFalse(parsed.npcNameplateSubtitle());
            assertEquals(24.5, parsed.npcNameplateRange());
            assertFalse(parsed.npcNameplateLineOfSight());
        }
    }

    @Test
    void invalidTypesAndMalformedJsonFallBackToDefaults() {
        assertEquals(
                new IndicatorConfig(true, false, false, true, true),
                IndicatorConfig.parse("{\"crosshair_prompt\": \"yes\", \"proximity_glyph\": false}"));
        assertEquals(
                IndicatorConfig.DEFAULT,
                IndicatorConfig.parse(
                        "{\"npc_nameplates\": \"far\", \"npc_nameplate_range\": 0, \"npc_nameplate_subtitle\": 1}"));
        assertEquals(IndicatorConfig.DEFAULT, IndicatorConfig.parse("{\"npc_nameplate_range\": -5}"));
        assertEquals(IndicatorConfig.DEFAULT, IndicatorConfig.parse("{\"npc_nameplate_range\": 100}"));
        assertEquals(IndicatorConfig.DEFAULT, IndicatorConfig.parse("[]"));
        assertEquals(IndicatorConfig.DEFAULT, IndicatorConfig.parse("not json"));
    }

    @Test
    void readsDefaultFileWrittenByDialogueClientConfig(@TempDir Path tempDir) {
        Path file = tempDir.resolve(DialogueClientConfig.FILE_NAME);
        assertEquals(40.0, DialogueClientConfig.load(file));
        assertEquals(IndicatorConfig.DEFAULT, IndicatorConfig.load(file));
        assertEquals(IndicatorConfig.DEFAULT, IndicatorConfig.load(tempDir.resolve("missing.json")));
    }

    @Test
    void writeBooleanOptionPreservesOtherSettings(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve(DialogueClientConfig.FILE_NAME);
        Files.writeString(file, "{\"text_speed\": 60, \"xaero_npc_markers\": true}");

        IndicatorConfig.writeBooleanOption(file, "xaero_npc_markers", false);

        assertEquals(60.0, DialogueClientConfig.load(file));
        assertFalse(IndicatorConfig.load(file).xaeroNpcMarkers());
        assertTrue(IndicatorConfig.load(file).crosshairPrompt());
    }
}
