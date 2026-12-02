package town.lampas.haruhi.client.indicator;

import java.util.Locale;
import java.util.Optional;

/** Client-side display mode for Haruhi NPC overhead nameplates in {@code config/haruhi-client.json}. */
public enum NpcNameplateMode {
    PROXIMITY("proximity"),
    HOVER("hover"),
    VANILLA("vanilla"),
    OFF("off");

    private final String jsonName;

    NpcNameplateMode(String jsonName) {
        this.jsonName = jsonName;
    }

    public String jsonName() {
        return jsonName;
    }

    public static Optional<NpcNameplateMode> parse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (NpcNameplateMode mode : values()) {
            if (mode.jsonName.equals(normalized)) {
                return Optional.of(mode);
            }
        }
        return Optional.empty();
    }
}
