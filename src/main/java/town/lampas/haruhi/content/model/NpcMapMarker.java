package town.lampas.haruhi.content.model;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Optional Xaero's World Map and Minimap marker settings on an {@link NpcProfile}.
 *
 * @param enabled whether placed copies of this NPC appear on Xaero's World Map and Minimap
 * @param label optional override shown on World Map hover; defaults to the NPC's name when empty
 * @param color optional 24-bit RGB border/pin accent color; defaults to {@link #DEFAULT_COLOR} when empty
 * @param icon optional texture id for a custom 2D map icon; mutually exclusive with {@code item}
 * @param item optional Minecraft item id whose item sprite is rendered on the map; mutually exclusive with {@code icon}
 */
public record NpcMapMarker(
        boolean enabled,
        Optional<Component> label,
        OptionalInt color,
        Optional<Identifier> icon,
        Optional<Identifier> item) {
    /** Haruhi gold accent color ({@code #FFD27F}). */
    public static final int DEFAULT_COLOR = 0xFFD27F;

    public static final NpcMapMarker DISABLED =
            new NpcMapMarker(false, Optional.empty(), OptionalInt.empty(), Optional.empty(), Optional.empty());

    public NpcMapMarker(boolean enabled, Optional<Component> label, OptionalInt color) {
        this(enabled, label, color, Optional.empty(), Optional.empty());
    }

    public NpcMapMarker {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(color, "color");
        Objects.requireNonNull(icon, "icon");
        Objects.requireNonNull(item, "item");
        if (color.isPresent() && (color.getAsInt() & 0xFFFFFF) != color.getAsInt()) {
            throw new IllegalArgumentException("color must be 24-bit RGB");
        }
        if (icon.isPresent() && item.isPresent()) {
            throw new IllegalArgumentException("map_marker cannot set both icon and item");
        }
    }

    /** The 24-bit RGB accent color, falling back to {@link #DEFAULT_COLOR}. */
    public int rgbColor() {
        return color.orElse(DEFAULT_COLOR);
    }
}
