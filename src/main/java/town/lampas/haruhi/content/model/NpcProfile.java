package town.lampas.haruhi.content.model;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * What an NPC is: its name, look and default conversation.
 *
 * @param model a GeckoLib model resource; empty means the built-in default humanoid model
 * @param texture the model's texture, or the skin texture when {@code model} is empty
 * @param animations a GeckoLib animation resource; empty means the model's own or the default humanoid set
 * @param portrait a 2D portrait texture the visual-novel screen shows instead of the 3D model, unless a node overrides it
 * @param dialogue the graph opened when a player interacts with the NPC; empty means the NPC does not talk
 * @param scale render and hitbox scale, 1 by default
 * @param mapMarker optional Xaero map/minimap marker settings; empty means no marker
 * @param nameplate optional overhead nameplate settings; empty uses {@link NpcNameplate#DEFAULT}
 */
public record NpcProfile(
        Identifier id,
        Component name,
        Optional<Identifier> model,
        Identifier texture,
        Optional<Identifier> animations,
        Optional<Identifier> portrait,
        Optional<Identifier> dialogue,
        float scale,
        Optional<NpcMapMarker> mapMarker,
        Optional<NpcNameplate> nameplate) {
    public NpcProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(animations, "animations");
        Objects.requireNonNull(portrait, "portrait");
        Objects.requireNonNull(dialogue, "dialogue");
        Objects.requireNonNull(mapMarker, "mapMarker");
        Objects.requireNonNull(nameplate, "nameplate");
    }

    public NpcProfile(
            Identifier id,
            Component name,
            Optional<Identifier> model,
            Identifier texture,
            Optional<Identifier> animations,
            Optional<Identifier> portrait,
            Optional<Identifier> dialogue,
            float scale) {
        this(id, name, model, texture, animations, portrait, dialogue, scale, Optional.empty(), Optional.empty());
    }

    public NpcProfile(
            Identifier id,
            Component name,
            Optional<Identifier> model,
            Identifier texture,
            Optional<Identifier> animations,
            Optional<Identifier> portrait,
            Optional<Identifier> dialogue,
            float scale,
            Optional<NpcMapMarker> mapMarker) {
        this(id, name, model, texture, animations, portrait, dialogue, scale, mapMarker, Optional.empty());
    }

    /** True when placed copies of this NPC should appear on Xaero's World Map and Minimap. */
    public boolean showOnMap() {
        return mapMarker.map(NpcMapMarker::enabled).orElse(false);
    }

    /** The nameplate settings for this profile, falling back to {@link NpcNameplate#DEFAULT}. */
    public NpcNameplate effectiveNameplate() {
        return nameplate.orElse(NpcNameplate.DEFAULT);
    }
}
