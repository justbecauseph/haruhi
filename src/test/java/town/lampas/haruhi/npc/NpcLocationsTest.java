package town.lampas.haruhi.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NpcLocationsTest {
    private static final UUID UUID_A = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID UUID_B = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Identifier PROFILE_A = Identifier.fromNamespaceAndPath("haruhi", "test/clerk");
    private static final Identifier PROFILE_B = Identifier.fromNamespaceAndPath("haruhi", "test/guard");

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void locationsSurviveSaveAndLoadInUuidOrder() {
        NpcLocations original = new NpcLocations();
        original.put(UUID_B, PROFILE_B, 10.5, 64.0, -3.25);
        original.put(UUID_A, PROFILE_A, -12.0, 70.0, 42.5);

        JsonElement saved = NpcLocations.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        NpcLocations loaded = NpcLocations.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();

        assertEquals(original.entries(), loaded.entries());
        assertEquals(List.of(UUID_A, UUID_B), loaded.entries().stream().map(NpcLocations.Entry::uuid).toList());
    }

    @Test
    void malformedEntriesAreSkippedWhileValidEntriesLoad() {
        String json = """
                {"npcs": [
                  {"uuid": "00000000-0000-0000-0000-000000000001", "profile": "haruhi:test/clerk", "x": 1.0, "y": 64.0, "z": 2.0},
                  {"uuid": "not-a-uuid", "profile": "haruhi:test/clerk", "x": 1.0, "y": 64.0, "z": 2.0},
                  {"uuid": "00000000-0000-0000-0000-000000000002", "profile": "bad id!", "x": 1.0, "y": 64.0, "z": 2.0}
                ]}
                """;

        NpcLocations loaded = NpcLocations.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();

        assertEquals(
                List.of(new NpcLocations.Entry(UUID_A, PROFILE_A, 1.0, 64.0, 2.0)),
                loaded.entries());
    }

    @Test
    void putDeduplicatesNearIdenticalCoordinatesAndMarksDirtyOnMoveOrProfileChange() {
        NpcLocations locations = new NpcLocations();
        assertTrue(locations.put(UUID_A, PROFILE_A, 10.0, 64.0, 20.0));
        assertTrue(locations.isDirty());

        locations.setDirty(false);
        assertFalse(locations.put(UUID_A, PROFILE_A, 10.005, 64.0, 20.0));
        assertFalse(locations.isDirty());

        assertTrue(locations.put(UUID_A, PROFILE_A, 11.0, 64.0, 20.0));
        assertTrue(locations.isDirty());

        locations.setDirty(false);
        assertTrue(locations.put(UUID_A, PROFILE_B, 11.0, 64.0, 20.0));
        assertTrue(locations.isDirty());
        assertEquals(Optional.of(PROFILE_B), locations.get(UUID_A).map(NpcLocations.Entry::profileId));
    }

    @Test
    void removeMarksDirtyOnlyWhenPresent() {
        NpcLocations locations = new NpcLocations();
        assertFalse(locations.remove(UUID_A));
        assertFalse(locations.isDirty());

        locations.put(UUID_A, PROFILE_A, 0.0, 64.0, 0.0);
        locations.setDirty(false);
        assertTrue(locations.remove(UUID_A));
        assertTrue(locations.isDirty());
        assertEquals(Optional.empty(), locations.get(UUID_A));
    }
}
