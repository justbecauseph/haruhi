package town.lampas.haruhi.network;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import town.lampas.haruhi.Haruhi;

/**
 * Server to client: every opted-in Haruhi NPC across all dimensions so Xaero's World Map and Minimap can render
 * markers even when an NPC's chunk is unloaded. Profile visuals and dimension ids are deduplicated so large clusters
 * sharing a profile transfer compactly.
 */
public record NpcMarkersPayload(
        List<ProfileVisual> profiles, List<Identifier> dimensions, List<Placement> placements)
        implements CustomPacketPayload {
    public static final Type<NpcMarkersPayload> TYPE = new Type<>(Haruhi.id("npc_markers"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<Identifier>> OPTIONAL_ID =
            ByteBufCodecs.optional(Identifier.STREAM_CODEC);

    private static final StreamCodec<RegistryFriendlyByteBuf, ProfileVisual> PROFILE_CODEC =
            StreamCodec.of(ProfileVisual::write, ProfileVisual::read);

    private static final StreamCodec<RegistryFriendlyByteBuf, Placement> PLACEMENT_CODEC =
            StreamCodec.of(Placement::write, Placement::read);

    public static final StreamCodec<RegistryFriendlyByteBuf, NpcMarkersPayload> STREAM_CODEC = StreamCodec.composite(
            PROFILE_CODEC.apply(ByteBufCodecs.list()),
            NpcMarkersPayload::profiles,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()),
            NpcMarkersPayload::dimensions,
            PLACEMENT_CODEC.apply(ByteBufCodecs.list()),
            NpcMarkersPayload::placements,
            NpcMarkersPayload::new);

    public NpcMarkersPayload {
        profiles = List.copyOf(profiles);
        dimensions = List.copyOf(dimensions);
        placements = List.copyOf(placements);
        for (Placement placement : placements) {
            if (placement.profileIndex() >= profiles.size()) {
                throw new IllegalArgumentException(
                        "profileIndex " + placement.profileIndex() + " out of bounds for " + profiles.size() + " profiles");
            }
            if (placement.dimensionIndex() >= dimensions.size()) {
                throw new IllegalArgumentException("dimensionIndex "
                        + placement.dimensionIndex()
                        + " out of bounds for "
                        + dimensions.size()
                        + " dimensions");
            }
        }
    }

    /** Deduplicates flat {@link Entry} records into a compact {@link NpcMarkersPayload}. */
    public static NpcMarkersPayload ofEntries(List<Entry> entries) {
        List<ProfileVisual> profiles = new ArrayList<>();
        Map<ProfileVisual, Integer> profileIndices = new LinkedHashMap<>();
        List<Identifier> dimensions = new ArrayList<>();
        Map<Identifier, Integer> dimensionIndices = new LinkedHashMap<>();
        List<Placement> placements = new ArrayList<>(entries.size());

        for (Entry entry : entries) {
            ProfileVisual visual = new ProfileVisual(
                    entry.profileId(),
                    entry.label(),
                    entry.portrait(),
                    entry.texture(),
                    entry.humanoid(),
                    entry.color(),
                    entry.icon(),
                    entry.item());
            int profileIndex = profileIndices.computeIfAbsent(visual, key -> {
                int index = profiles.size();
                profiles.add(key);
                return index;
            });
            int dimensionIndex = dimensionIndices.computeIfAbsent(entry.dimension(), key -> {
                int index = dimensions.size();
                dimensions.add(key);
                return index;
            });
            placements.add(new Placement(entry.id(), profileIndex, dimensionIndex, entry.x(), entry.y(), entry.z()));
        }
        return new NpcMarkersPayload(profiles, dimensions, placements);
    }

    /** Expands every placement with its referenced {@link ProfileVisual} and dimension id. */
    public List<Entry> markers() {
        if (placements.isEmpty()) {
            return List.of();
        }
        List<Entry> expanded = new ArrayList<>(placements.size());
        for (Placement placement : placements) {
            expanded.add(placement.toEntry(
                    profiles.get(placement.profileIndex()), dimensions.get(placement.dimensionIndex())));
        }
        return List.copyOf(expanded);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Shared visual metadata for one opted-in NPC profile. */
    public record ProfileVisual(
            Identifier profileId,
            Component label,
            Optional<Identifier> portrait,
            Identifier texture,
            boolean humanoid,
            int color,
            Optional<Identifier> icon,
            Optional<Identifier> item) {
        public ProfileVisual {
            Objects.requireNonNull(profileId, "profileId");
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(portrait, "portrait");
            Objects.requireNonNull(texture, "texture");
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(item, "item");
            color = color & 0xFFFFFF;
        }

        private static void write(RegistryFriendlyByteBuf buf, ProfileVisual visual) {
            Identifier.STREAM_CODEC.encode(buf, visual.profileId);
            ComponentSerialization.STREAM_CODEC.encode(buf, visual.label);
            OPTIONAL_ID.encode(buf, visual.portrait);
            Identifier.STREAM_CODEC.encode(buf, visual.texture);
            ByteBufCodecs.BOOL.encode(buf, visual.humanoid);
            ByteBufCodecs.VAR_INT.encode(buf, visual.color);
            OPTIONAL_ID.encode(buf, visual.icon);
            OPTIONAL_ID.encode(buf, visual.item);
        }

        private static ProfileVisual read(RegistryFriendlyByteBuf buf) {
            return new ProfileVisual(
                    Identifier.STREAM_CODEC.decode(buf),
                    ComponentSerialization.STREAM_CODEC.decode(buf),
                    OPTIONAL_ID.decode(buf),
                    Identifier.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    OPTIONAL_ID.decode(buf),
                    OPTIONAL_ID.decode(buf));
        }
    }

    /** Compact placed NPC instance referencing deduplicated {@link ProfileVisual} and dimension tables. */
    public record Placement(UUID id, int profileIndex, int dimensionIndex, double x, double y, double z) {
        public Placement {
            Objects.requireNonNull(id, "id");
            if (profileIndex < 0) {
                throw new IllegalArgumentException("profileIndex must be non-negative: " + profileIndex);
            }
            if (dimensionIndex < 0) {
                throw new IllegalArgumentException("dimensionIndex must be non-negative: " + dimensionIndex);
            }
        }

        public Entry toEntry(ProfileVisual profile, Identifier dimension) {
            return new Entry(
                    id,
                    profile.profileId(),
                    dimension,
                    x,
                    y,
                    z,
                    profile.label(),
                    profile.portrait(),
                    profile.texture(),
                    profile.humanoid(),
                    profile.color(),
                    profile.icon(),
                    profile.item());
        }

        private static void write(RegistryFriendlyByteBuf buf, Placement placement) {
            UUIDUtil.STREAM_CODEC.encode(buf, placement.id);
            ByteBufCodecs.VAR_INT.encode(buf, placement.profileIndex);
            ByteBufCodecs.VAR_INT.encode(buf, placement.dimensionIndex);
            ByteBufCodecs.DOUBLE.encode(buf, placement.x);
            ByteBufCodecs.DOUBLE.encode(buf, placement.y);
            ByteBufCodecs.DOUBLE.encode(buf, placement.z);
        }

        private static Placement read(RegistryFriendlyByteBuf buf) {
            return new Placement(
                    UUIDUtil.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf));
        }
    }

    /** One map-visible NPC instance and the resolved visual attributes needed on the client. */
    public record Entry(
            UUID id,
            Identifier profileId,
            Identifier dimension,
            double x,
            double y,
            double z,
            Component label,
            Optional<Identifier> portrait,
            Identifier texture,
            boolean humanoid,
            int color,
            Optional<Identifier> icon,
            Optional<Identifier> item) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(profileId, "profileId");
            Objects.requireNonNull(dimension, "dimension");
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(portrait, "portrait");
            Objects.requireNonNull(texture, "texture");
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(item, "item");
            color = color & 0xFFFFFF;
        }
    }
}
