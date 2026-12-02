package town.lampas.haruhi.content.model;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.network.chat.Component;

/**
 * Optional overhead nameplate settings on an {@link NpcProfile}.
 *
 * @param visibility when the overhead nameplate appears for this NPC
 * @param subtitle optional role badge text shown below the NPC's name; empty defaults to {@code "NPC"}
 * @param showSubtitle whether to show the role badge below the NPC's name
 * @param color optional 24-bit RGB fallback color for the NPC's name line
 */
public record NpcNameplate(
        Visibility visibility, Optional<Component> subtitle, boolean showSubtitle, OptionalInt color) {

    public static final NpcNameplate DEFAULT =
            new NpcNameplate(Visibility.DEFAULT, Optional.empty(), true, OptionalInt.empty());

    public NpcNameplate {
        Objects.requireNonNull(visibility, "visibility");
        Objects.requireNonNull(subtitle, "subtitle");
        Objects.requireNonNull(color, "color");
        if (color.isPresent() && (color.getAsInt() & 0xFFFFFF) != color.getAsInt()) {
            throw new IllegalArgumentException("color must be 24-bit RGB");
        }
    }

    /** Controls when an NPC's overhead nameplate is shown. */
    public enum Visibility {
        DEFAULT("default"),
        ALWAYS("always"),
        HOVER("hover"),
        HIDDEN("hidden");

        private final String jsonName;

        Visibility(String jsonName) {
            this.jsonName = jsonName;
        }

        public String jsonName() {
            return jsonName;
        }

        public static Optional<Visibility> parse(String raw) {
            for (Visibility value : values()) {
                if (value.jsonName.equals(raw)) {
                    return Optional.of(value);
                }
            }
            return Optional.empty();
        }
    }
}
