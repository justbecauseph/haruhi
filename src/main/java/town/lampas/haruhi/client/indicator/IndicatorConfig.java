package town.lampas.haruhi.client.indicator;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import town.lampas.haruhi.client.dialogue.DialogueClientConfig;

/**
 * Client-side visual indicator toggles read from {@code config/haruhi-client.json}. Missing keys default silently so
 * existing client configs keep working; invalid values or unreadable files log a warning and use the defaults.
 */
public record IndicatorConfig(
        boolean crosshairPrompt,
        boolean proximityGlyph,
        boolean ambientGlints,
        boolean goldBlockOutline,
        boolean xaeroNpcMarkers,
        NpcNameplateMode npcNameplates,
        boolean npcNameplateSubtitle,
        double npcNameplateRange,
        boolean npcNameplateLineOfSight) {
    public static final double DEFAULT_NAMEPLATE_RANGE = 16.0;
    public static final double MAX_NAMEPLATE_RANGE = 64.0;
    public static final IndicatorConfig DEFAULT = new IndicatorConfig(
            true,
            true,
            false,
            true,
            true,
            NpcNameplateMode.PROXIMITY,
            true,
            DEFAULT_NAMEPLATE_RANGE,
            true);

    private static final String CROSSHAIR_PROMPT_KEY = "crosshair_prompt";
    private static final String PROXIMITY_GLYPH_KEY = "proximity_glyph";
    private static final String AMBIENT_GLINTS_KEY = "ambient_glints";
    private static final String GOLD_BLOCK_OUTLINE_KEY = "gold_block_outline";
    private static final String XAERO_NPC_MARKERS_KEY = "xaero_npc_markers";
    private static final String NPC_NAMEPLATES_KEY = "npc_nameplates";
    private static final String NPC_NAMEPLATE_SUBTITLE_KEY = "npc_nameplate_subtitle";
    private static final String NPC_NAMEPLATE_RANGE_KEY = "npc_nameplate_range";
    private static final String NPC_NAMEPLATE_LINE_OF_SIGHT_KEY = "npc_nameplate_line_of_sight";
    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Logger LOGGER = LoggerFactory.getLogger("Haruhi/indicator");

    public IndicatorConfig {
        Objects.requireNonNull(npcNameplates, "npcNameplates");
    }

    public IndicatorConfig(
            boolean crosshairPrompt,
            boolean proximityGlyph,
            boolean ambientGlints,
            boolean goldBlockOutline) {
        this(crosshairPrompt, proximityGlyph, ambientGlints, goldBlockOutline, DEFAULT.xaeroNpcMarkers);
    }

    public IndicatorConfig(
            boolean crosshairPrompt,
            boolean proximityGlyph,
            boolean ambientGlints,
            boolean goldBlockOutline,
            boolean xaeroNpcMarkers) {
        this(
                crosshairPrompt,
                proximityGlyph,
                ambientGlints,
                goldBlockOutline,
                xaeroNpcMarkers,
                DEFAULT.npcNameplates,
                DEFAULT.npcNameplateSubtitle,
                DEFAULT.npcNameplateRange,
                DEFAULT.npcNameplateLineOfSight);
    }

    /** Parses indicator flags from {@code json}, falling back to {@link #DEFAULT} on malformed input or bad types. */
    public static IndicatorConfig parse(String json) {
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                LOGGER.warn("{} is not a JSON object; using default indicator settings",
                        DialogueClientConfig.FILE_NAME);
                return DEFAULT;
            }
            JsonObject obj = root.getAsJsonObject();
            return new IndicatorConfig(
                    readBoolean(obj, CROSSHAIR_PROMPT_KEY, DEFAULT.crosshairPrompt),
                    readBoolean(obj, PROXIMITY_GLYPH_KEY, DEFAULT.proximityGlyph),
                    readBoolean(obj, AMBIENT_GLINTS_KEY, DEFAULT.ambientGlints),
                    readBoolean(obj, GOLD_BLOCK_OUTLINE_KEY, DEFAULT.goldBlockOutline),
                    readBoolean(obj, XAERO_NPC_MARKERS_KEY, DEFAULT.xaeroNpcMarkers),
                    readNameplateMode(obj, NPC_NAMEPLATES_KEY, DEFAULT.npcNameplates),
                    readBoolean(obj, NPC_NAMEPLATE_SUBTITLE_KEY, DEFAULT.npcNameplateSubtitle),
                    readRange(obj, NPC_NAMEPLATE_RANGE_KEY, DEFAULT.npcNameplateRange),
                    readBoolean(obj, NPC_NAMEPLATE_LINE_OF_SIGHT_KEY, DEFAULT.npcNameplateLineOfSight));
        } catch (RuntimeException invalid) {
            LOGGER.warn("{} is not valid JSON; using default indicator settings", DialogueClientConfig.FILE_NAME);
            return DEFAULT;
        }
    }

    /** Reads indicator settings from {@code file}, returning {@link #DEFAULT} if the file does not exist or fails. */
    public static IndicatorConfig load(Path file) {
        if (!Files.isRegularFile(file)) {
            return DEFAULT;
        }
        try {
            return parse(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            LOGGER.warn("Could not read {}; using default indicator settings", file, unreadable);
            return DEFAULT;
        }
    }

    /** Updates one boolean property in {@code file} while preserving all other settings. */
    public static void writeBooleanOption(Path file, String key, boolean value) {
        JsonObject obj = readObjectOrDefault(file);
        obj.addProperty(key, value);
        String formatted = PRETTY_GSON.toJson(obj).replace("\r\n", "\n") + "\n";
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(file, formatted, StandardCharsets.UTF_8);
        } catch (IOException unwritable) {
            LOGGER.warn("Could not update {} in {}", key, file, unwritable);
        }
    }

    private static JsonObject readObjectOrDefault(Path file) {
        if (Files.isRegularFile(file)) {
            try {
                JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (root.isJsonObject()) {
                    return root.getAsJsonObject();
                }
            } catch (IOException | RuntimeException ignored) {
                // Fall back to default template when the file cannot be read or parsed as an object.
            }
        }
        return JsonParser.parseString(DialogueClientConfig.defaultContent()).getAsJsonObject();
    }

    private static boolean readBoolean(JsonObject obj, String key, boolean fallback) {
        if (!obj.has(key)) {
            return fallback;
        }
        JsonElement value = obj.get(key);
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
            return value.getAsBoolean();
        }
        LOGGER.warn("{} has a non-boolean {}; using {}", DialogueClientConfig.FILE_NAME, key, fallback);
        return fallback;
    }

    private static NpcNameplateMode readNameplateMode(JsonObject obj, String key, NpcNameplateMode fallback) {
        if (!obj.has(key)) {
            return fallback;
        }
        JsonElement value = obj.get(key);
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            var parsed = NpcNameplateMode.parse(value.getAsString());
            if (parsed.isPresent()) {
                return parsed.get();
            }
        }
        LOGGER.warn("{} has an invalid {}; using {}", DialogueClientConfig.FILE_NAME, key, fallback.jsonName());
        return fallback;
    }

    private static double readRange(JsonObject obj, String key, double fallback) {
        if (!obj.has(key)) {
            return fallback;
        }
        JsonElement value = obj.get(key);
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            double range = value.getAsDouble();
            if (Double.isFinite(range) && range > 0.0 && range <= MAX_NAMEPLATE_RANGE) {
                return range;
            }
        }
        LOGGER.warn("{} has an invalid {}; using {}", DialogueClientConfig.FILE_NAME, key, fallback);
        return fallback;
    }
}
