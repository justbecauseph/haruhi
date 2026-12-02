package town.lampas.haruhi.npc;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import town.lampas.haruhi.Haruhi;

/**
 * One dimension's persistent index of placed Haruhi NPCs, keyed by entity UUID and saved in that dimension's
 * {@code data/haruhi/npc_locations.dat}. Server thread only.
 *
 * <p>Allows Xaero's World Map and Minimap to show opted-in NPCs even when their chunks are unloaded. Loading skips
 * malformed entries rather than discarding the rest of the file.
 */
public final class NpcLocations extends SavedData {
    static final Identifier ID = Haruhi.id("npc_locations");
    private static final String NPCS = "npcs";
    private static final double POSITION_EPSILON = 0.01;

    /** One persisted NPC location and its profile id. */
    public record Entry(UUID uuid, Identifier profileId, double x, double y, double z) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("uuid").forGetter(Entry::uuid),
                Identifier.CODEC.fieldOf("profile").forGetter(Entry::profileId),
                Codec.DOUBLE.fieldOf("x").forGetter(Entry::x),
                Codec.DOUBLE.fieldOf("y").forGetter(Entry::y),
                Codec.DOUBLE.fieldOf("z").forGetter(Entry::z)
        ).apply(instance, Entry::new));

        public Entry {
            Objects.requireNonNull(uuid, "uuid");
            Objects.requireNonNull(profileId, "profileId");
        }

        boolean matches(Identifier otherProfile, double otherX, double otherY, double otherZ) {
            return profileId.equals(otherProfile)
                    && Math.abs(x - otherX) < POSITION_EPSILON
                    && Math.abs(y - otherY) < POSITION_EPSILON
                    && Math.abs(z - otherZ) < POSITION_EPSILON;
        }
    }

    public static final Codec<NpcLocations> CODEC = Codec.of(
            Entry.CODEC.listOf().fieldOf(NPCS).codec().comap(NpcLocations::entries),
            new TolerantDecoder());

    public static final SavedDataType<NpcLocations> TYPE = new SavedDataType<>(ID, NpcLocations::new, CODEC, null);

    private final Map<UUID, Entry> entries = new HashMap<>();

    public NpcLocations() {}

    /** The level's persisted NPC locations, loaded from its data folder on first access. */
    public static NpcLocations of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public Optional<Entry> get(UUID uuid) {
        return Optional.ofNullable(entries.get(uuid));
    }

    /**
     * Records or updates an NPC's profile and coordinates. Returns true and marks dirty only when the entry is new or
     * changed beyond {@link #POSITION_EPSILON}.
     */
    public boolean put(UUID uuid, Identifier profileId, double x, double y, double z) {
        Objects.requireNonNull(uuid, "uuid");
        Objects.requireNonNull(profileId, "profileId");
        Entry existing = entries.get(uuid);
        if (existing != null && existing.matches(profileId, x, y, z)) {
            return false;
        }
        entries.put(uuid, new Entry(uuid, profileId, x, y, z));
        setDirty();
        return true;
    }

    /** Removes an NPC entry by UUID, returning true and marking dirty only if one was present. */
    public boolean remove(UUID uuid) {
        if (entries.remove(uuid) == null) {
            return false;
        }
        setDirty();
        return true;
    }

    /** All entries in UUID order for stable saving and deterministic sync. */
    public List<Entry> entries() {
        List<Entry> sorted = new ArrayList<>(entries.values());
        sorted.sort(Comparator.comparing(Entry::uuid));
        return List.copyOf(sorted);
    }

    /** Reads the {@code npcs} list entry by entry, skipping entries that fail to decode. */
    private static final class TolerantDecoder implements Decoder<NpcLocations> {
        @Override
        public <T> DataResult<Pair<NpcLocations, T>> decode(DynamicOps<T> ops, T input) {
            return ops.getMap(input).map(map -> {
                NpcLocations data = new NpcLocations();
                T list = map.get(NPCS);
                if (list == null) {
                    return Pair.of(data, input);
                }
                DataResult<Stream<T>> elements = ops.getStream(list);
                if (elements.result().isEmpty()) {
                    Haruhi.LOGGER.warn("Haruhi NPC locations: '{}' is not a list; no NPC locations were loaded", NPCS);
                    return Pair.of(data, input);
                }
                elements.result().get().forEach(element -> {
                    DataResult<Entry> entry = Entry.CODEC.parse(ops, element);
                    entry.result().ifPresentOrElse(
                            read -> data.entries.put(read.uuid(), read),
                            () -> Haruhi.LOGGER.warn("Haruhi NPC locations: skipped an entry that does not decode: {}",
                                    entry.error().map(DataResult.Error::message).orElse("?")));
                });
                return Pair.of(data, input);
            });
        }
    }
}
