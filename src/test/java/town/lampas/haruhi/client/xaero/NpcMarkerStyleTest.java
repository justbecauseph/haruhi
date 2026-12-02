package town.lampas.haruhi.client.xaero;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import town.lampas.haruhi.network.NpcMarkersPayload;

class NpcMarkerStyleTest {
    private static final Identifier PORTRAIT = Identifier.fromNamespaceAndPath("haruhi", "textures/portrait/clerk.png");
    private static final Identifier SKIN = Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");
    private static final Identifier CUSTOM_ICON =
            Identifier.fromNamespaceAndPath("haruhi", "textures/gui/map_icon/guild.png");
    private static final Identifier ITEM_EMERALD = Identifier.withDefaultNamespace("emerald");

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static NpcMarkersPayload.Entry entry(
            Optional<Identifier> portrait,
            boolean humanoid,
            Optional<Identifier> icon,
            Optional<Identifier> item) {
        return new NpcMarkersPayload.Entry(
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                Identifier.fromNamespaceAndPath("haruhi", "clerk"),
                Identifier.withDefaultNamespace("overworld"),
                0.0,
                64.0,
                0.0,
                Component.literal("Clerk"),
                portrait,
                SKIN,
                humanoid,
                0xFFD27F,
                icon,
                item);
    }

    private static NpcMarkersPayload.Entry entry(Optional<Identifier> portrait, boolean humanoid) {
        return entry(portrait, humanoid, Optional.empty(), Optional.empty());
    }

    @Test
    void prefersCustomIconThenItemIconBeforePortraitHumanoidFaceAndPin() {
        Set<Identifier> assets = Set.of(CUSTOM_ICON, PORTRAIT, SKIN);
        Set<Identifier> items = Set.of(ITEM_EMERALD);

        NpcMarkerStyle.ResolvedIcon customResolved = NpcMarkerStyle.resolve(
                entry(Optional.of(PORTRAIT), true, Optional.of(CUSTOM_ICON), Optional.empty()),
                assets::contains,
                items::contains);
        assertEquals(NpcMarkerStyle.IconKind.CUSTOM_ICON, customResolved.kind());
        assertEquals(CUSTOM_ICON, customResolved.texture());
        assertNull(customResolved.itemId());
        assertEquals(0xFFFFD27F, customResolved.argbBorder());

        NpcMarkerStyle.ResolvedIcon itemResolved = NpcMarkerStyle.resolve(
                entry(Optional.of(PORTRAIT), true, Optional.empty(), Optional.of(ITEM_EMERALD)),
                assets::contains,
                items::contains);
        assertEquals(NpcMarkerStyle.IconKind.ITEM_ICON, itemResolved.kind());
        assertNull(itemResolved.texture());
        assertEquals(ITEM_EMERALD, itemResolved.itemId());

        // Missing custom icon falls through to portrait / humanoid face / pin.
        NpcMarkerStyle.ResolvedIcon missingCustom = NpcMarkerStyle.resolve(
                entry(Optional.of(PORTRAIT), true, Optional.of(CUSTOM_ICON), Optional.empty()),
                Set.of(PORTRAIT, SKIN)::contains,
                items::contains);
        assertEquals(NpcMarkerStyle.IconKind.PORTRAIT, missingCustom.kind());

        // Missing item falls through to portrait / humanoid face / pin.
        NpcMarkerStyle.ResolvedIcon missingItem = NpcMarkerStyle.resolve(
                entry(Optional.empty(), false, Optional.empty(), Optional.of(ITEM_EMERALD)),
                assets::contains,
                id -> false);
        assertEquals(NpcMarkerStyle.IconKind.PIN, missingItem.kind());
    }

    @Test
    void prefersPortraitOverHumanoidFaceOverPinFallback() {
        Set<Identifier> assets = Set.of(PORTRAIT, SKIN);
        NpcMarkerStyle.ResolvedIcon resolved = NpcMarkerStyle.resolve(entry(Optional.of(PORTRAIT), true), assets::contains);
        assertEquals(NpcMarkerStyle.IconKind.PORTRAIT, resolved.kind());
        assertEquals(PORTRAIT, resolved.texture());
        assertEquals(0xFFFFD27F, resolved.argbBorder());
    }

    @Test
    void fallsBackToHumanoidFaceWhenPortraitIsMissingOrAbsent() {
        Set<Identifier> assets = Set.of(SKIN);
        NpcMarkerStyle.ResolvedIcon resolvedMissingPortrait =
                NpcMarkerStyle.resolve(entry(Optional.of(PORTRAIT), true), assets::contains);
        assertEquals(NpcMarkerStyle.IconKind.HUMANOID_FACE, resolvedMissingPortrait.kind());
        assertEquals(SKIN, resolvedMissingPortrait.texture());

        NpcMarkerStyle.ResolvedIcon resolvedNoPortrait =
                NpcMarkerStyle.resolve(entry(Optional.empty(), true), assets::contains);
        assertEquals(NpcMarkerStyle.IconKind.HUMANOID_FACE, resolvedNoPortrait.kind());
    }

    @Test
    void fallsBackToPinForGeckoModelsWithoutPortraitOrMissingSkin() {
        Set<Identifier> assets = Set.of(SKIN);
        NpcMarkerStyle.ResolvedIcon geckoWithoutPortrait =
                NpcMarkerStyle.resolve(entry(Optional.empty(), false), assets::contains);
        assertEquals(NpcMarkerStyle.IconKind.PIN, geckoWithoutPortrait.kind());
        assertNull(geckoWithoutPortrait.texture());

        NpcMarkerStyle.ResolvedIcon missingSkin =
                NpcMarkerStyle.resolve(entry(Optional.empty(), true), id -> false);
        assertEquals(NpcMarkerStyle.IconKind.PIN, missingSkin.kind());
    }

    @Test
    void caveModeHidesMarkersFarAboveOrBelowCamera() {
        assertTrue(NpcMarkerStyle.visibleInCave(false, 120.0, 20.0));
        assertTrue(NpcMarkerStyle.visibleInCave(true, 64.0, 40.0));
        assertFalse(NpcMarkerStyle.visibleInCave(true, 65.0, 40.0));
        assertFalse(NpcMarkerStyle.visibleInCave(true, 10.0, 40.0));
    }

    @Test
    void indexPayloadResolvesEachProfileOnceAndGroupsByDimension() {
        Identifier overworld = Identifier.withDefaultNamespace("overworld");
        Identifier nether = Identifier.withDefaultNamespace("the_nether");
        NpcMarkersPayload.ProfileVisual clerk = new NpcMarkersPayload.ProfileVisual(
                Identifier.fromNamespaceAndPath("lampas", "guild/receptionist"),
                Component.literal("Receptionist"),
                Optional.of(PORTRAIT),
                SKIN,
                true,
                0xFFD27F,
                Optional.empty(),
                Optional.of(ITEM_EMERALD));
        NpcMarkersPayload payload = new NpcMarkersPayload(
                List.of(clerk),
                List.of(overworld, nether),
                List.of(
                        new NpcMarkersPayload.Placement(new UUID(0, 1), 0, 0, 10, 64, 10),
                        new NpcMarkersPayload.Placement(new UUID(0, 2), 0, 0, 20, 64, 20),
                        new NpcMarkersPayload.Placement(new UUID(0, 3), 0, 0, 30, 64, 30),
                        new NpcMarkersPayload.Placement(new UUID(0, 4), 0, 0, 40, 64, 40),
                        new NpcMarkersPayload.Placement(new UUID(0, 5), 0, 1, 50, 64, 50)));

        AtomicInteger assetChecks = new AtomicInteger();
        AtomicInteger itemChecks = new AtomicInteger();
        Set<Identifier> assetsWithPortrait = Set.of(PORTRAIT, SKIN);
        Map<Identifier, List<NpcMarkerStyle.ResolvedMarker>> firstPass = NpcMarkerStyle.indexPayload(
                payload,
                id -> {
                    assetChecks.incrementAndGet();
                    return assetsWithPortrait.contains(id);
                },
                id -> {
                    itemChecks.incrementAndGet();
                    return id.equals(ITEM_EMERALD);
                });
        assertEquals(0, assetChecks.get());
        assertEquals(1, itemChecks.get());
        assertEquals(4, firstPass.get(overworld).size());
        assertEquals(1, firstPass.get(nether).size());
        assertEquals(NpcMarkerStyle.IconKind.ITEM_ICON, firstPass.get(overworld).getFirst().icon().kind());

        Set<Identifier> assetsWithoutPortrait = Set.of(SKIN);
        Map<Identifier, List<NpcMarkerStyle.ResolvedMarker>> reloaded =
                NpcMarkerStyle.indexPayload(payload, assetsWithoutPortrait::contains, id -> false);
        assertEquals(NpcMarkerStyle.IconKind.HUMANOID_FACE, reloaded.get(overworld).getFirst().icon().kind());
    }

    @Test
    void curatedBuiltInMapIconsExistAsPngResources() throws IOException {
        List<String> icons = List.of(
                "guild", "quest", "shop", "speech", "smith", "potion", "inn", "book", "sword", "crown", "compass",
                "chest");
        for (String name : icons) {
            String resource = "assets/haruhi/textures/gui/map_icon/" + name + ".png";
            try (InputStream in = NpcMarkerStyleTest.class.getClassLoader().getResourceAsStream(resource)) {
                assertNotNull(in, () -> "Missing map icon resource: " + resource);
                byte[] header = in.readNBytes(8);
                assertEquals(8, header.length, () -> "Short PNG header in " + resource);
                assertEquals((byte) 0x89, header[0]);
                assertEquals((byte) 'P', header[1]);
                assertEquals((byte) 'N', header[2]);
                assertEquals((byte) 'G', header[3]);
            }
        }
    }

    @Test
    void filtersMinimapRangeAndWorldMapZoom() {
        assertTrue(NpcMarkerStyle.withinMinimapRange(512.0, 0.0, 0.0, 0.0));
        assertFalse(NpcMarkerStyle.withinMinimapRange(512.1, 0.0, 0.0, 0.0));
        assertTrue(NpcMarkerStyle.withinMinimapRange(-500.0, -500.0, -200.0, -200.0));
        assertFalse(NpcMarkerStyle.withinMinimapRange(-600.0, -600.0, -200.0, -200.0));

        assertFalse(NpcMarkerStyle.visibleAtWorldMapZoom(0.25));
        assertFalse(NpcMarkerStyle.visibleAtWorldMapZoom(0.49));
        assertTrue(NpcMarkerStyle.visibleAtWorldMapZoom(0.5));
        assertTrue(NpcMarkerStyle.visibleAtWorldMapZoom(2.0));
    }

    @Test
    void mapsWorldCoordinatesToXaeroRegionAndTileChunkCells() {
        NpcMarkerStyle.WorldMapCell origin = NpcMarkerStyle.worldMapCell(0.5, 0.5);
        assertEquals(new NpcMarkerStyle.WorldMapCell(0, 0, 0, 0, 0, 0, 0, 0), origin);

        NpcMarkerStyle.WorldMapCell negativeNearOrigin = NpcMarkerStyle.worldMapCell(-0.5, -0.5);
        assertEquals(new NpcMarkerStyle.WorldMapCell(-1, -1, 7, 7, 63, 63, 48, 48), negativeNearOrigin);

        NpcMarkerStyle.WorldMapCell negativeTileEdge = NpcMarkerStyle.worldMapCell(-64.5, -512.5);
        assertEquals(new NpcMarkerStyle.WorldMapCell(-1, -2, 6, 7, 63, 63, 48, 48), negativeTileEdge);

        NpcMarkerStyle.WorldMapCell farOverworld = NpcMarkerStyle.worldMapCell(17000.25, -16999.75);
        assertEquals(new NpcMarkerStyle.WorldMapCell(33, -34, 1, 6, 40, 24, 32, 16), farOverworld);
    }
}
