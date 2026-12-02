package town.lampas.haruhi.client.xaero;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import town.lampas.haruhi.network.NpcMarkersPayload;

/**
 * Pure icon, color, spatial filtering, and caching helpers for Xaero NPC map markers. Kept free of {@code xaero.*}
 * classes so unit tests can exercise every branch without Xaero on the test classpath.
 */
final class NpcMarkerStyle {
    /** Maximum vertical distance from the camera entity before cave mode hides an NPC marker. */
    static final double CAVE_VERTICAL_THRESHOLD = 24.0;
    /** Horizontal range beyond which minimap markers are skipped before coordinate projection. */
    static final double MINIMAP_MAX_DISTANCE = 512.0;
    static final double MINIMAP_MAX_DISTANCE_SQ = MINIMAP_MAX_DISTANCE * MINIMAP_MAX_DISTANCE;
    /** Minimum World Map zoom scale required before NPC markers are rendered. */
    static final double WORLD_MAP_MIN_ZOOM = 0.5;

    static final int OUTER_SHADOW_COLOR = 0xCC0E0D0C;
    static final int HOVER_OUTLINE_COLOR = 0xFFFFFFFF;
    static final int PIN_CENTER_COLOR = 0xFFFFF3C4;

    private NpcMarkerStyle() {}

    enum IconKind {
        PORTRAIT,
        HUMANOID_FACE,
        PIN
    }

    record ResolvedIcon(IconKind kind, @Nullable Identifier texture, int argbBorder) {}

    record ResolvedMarker(NpcMarkersPayload.Entry entry, ResolvedIcon icon) {}

    /** Precomputed Xaero World Map region, tile chunk, and in-region pixel coordinates for an integer block position. */
    record WorldMapCell(
            int regionX,
            int regionZ,
            int tileChunkX,
            int tileChunkZ,
            int localX,
            int localZ,
            int chunkBaseX,
            int chunkBaseZ) {}

    /**
     * Resolves which icon to draw for a marker:
     * <ol>
     *   <li>the NPC's 2D {@code portrait} when present and available in loaded resource packs;</li>
     *   <li>the 8×8 humanoid face (with hat layer) when the NPC uses the default humanoid model and its skin exists;</li>
     *   <li>otherwise a colored pin fallback.</li>
     * </ol>
     */
    static ResolvedIcon resolve(NpcMarkersPayload.Entry entry, Predicate<Identifier> resourceExists) {
        return resolve(entry.portrait(), entry.humanoid(), entry.texture(), entry.color(), resourceExists);
    }

    static ResolvedIcon resolve(NpcMarkersPayload.ProfileVisual profile, Predicate<Identifier> resourceExists) {
        return resolve(profile.portrait(), profile.humanoid(), profile.texture(), profile.color(), resourceExists);
    }

    private static ResolvedIcon resolve(
            Optional<Identifier> portrait,
            boolean humanoid,
            Identifier texture,
            int color,
            Predicate<Identifier> resourceExists) {
        int border = opaqueColor(color);
        if (portrait.isPresent() && resourceExists.test(portrait.get())) {
            return new ResolvedIcon(IconKind.PORTRAIT, portrait.get(), border);
        }
        if (humanoid && resourceExists.test(texture)) {
            return new ResolvedIcon(IconKind.HUMANOID_FACE, texture, border);
        }
        return new ResolvedIcon(IconKind.PIN, null, border);
    }

    /**
     * Resolves each unique profile once and indexes markers into immutable per-dimension lists so render passes do zero
     * per-frame allocations or resource lookups.
     */
    static Map<Identifier, List<ResolvedMarker>> indexPayload(
            NpcMarkersPayload payload, Predicate<Identifier> resourceExists) {
        if (payload.placements().isEmpty()) {
            return Map.of();
        }
        List<NpcMarkersPayload.ProfileVisual> profiles = payload.profiles();
        ResolvedIcon[] resolvedIcons = new ResolvedIcon[profiles.size()];
        for (int i = 0; i < profiles.size(); i++) {
            resolvedIcons[i] = resolve(profiles.get(i), resourceExists);
        }

        List<Identifier> dimensions = payload.dimensions();
        Map<Identifier, List<ResolvedMarker>> grouped = new HashMap<>(dimensions.size());
        for (NpcMarkersPayload.Placement placement : payload.placements()) {
            NpcMarkersPayload.ProfileVisual profile = profiles.get(placement.profileIndex());
            Identifier dimension = dimensions.get(placement.dimensionIndex());
            ResolvedIcon icon = resolvedIcons[placement.profileIndex()];
            grouped.computeIfAbsent(dimension, ignored -> new ArrayList<>())
                    .add(new ResolvedMarker(placement.toEntry(profile, dimension), icon));
        }
        Map<Identifier, List<ResolvedMarker>> immutable = new HashMap<>(grouped.size());
        for (Map.Entry<Identifier, List<ResolvedMarker>> entry : grouped.entrySet()) {
            immutable.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return Map.copyOf(immutable);
    }

    /** Hides markers more than {@link #CAVE_VERTICAL_THRESHOLD} blocks above or below the camera while in cave mode. */
    static boolean visibleInCave(boolean cave, double markerY, double cameraY) {
        return !cave || Math.abs(markerY - cameraY) <= CAVE_VERTICAL_THRESHOLD;
    }

    static boolean withinMinimapRange(double markerX, double markerZ, double cameraX, double cameraZ) {
        double dx = markerX - cameraX;
        double dz = markerZ - cameraZ;
        return dx * dx + dz * dz <= MINIMAP_MAX_DISTANCE_SQ;
    }

    static boolean visibleAtWorldMapZoom(double scale) {
        return scale >= WORLD_MAP_MIN_ZOOM;
    }

    /** Computes Xaero World Map region (512×512), tile chunk (64×64), and 16×16 chunk-local coordinates for (x, z). */
    static WorldMapCell worldMapCell(double x, double z) {
        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);
        int regionX = blockX >> 9;
        int regionZ = blockZ >> 9;
        int tileChunkX = (blockX >> 6) & 7;
        int tileChunkZ = (blockZ >> 6) & 7;
        int localX = blockX & 63;
        int localZ = blockZ & 63;
        return new WorldMapCell(
                regionX, regionZ, tileChunkX, tileChunkZ, localX, localZ, localX & ~15, localZ & ~15);
    }

    static int opaqueColor(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }

    static int darken(int rgb, float factor) {
        int r = Math.clamp(Math.round(((rgb >> 16) & 0xFF) * factor), 0, 255);
        int g = Math.clamp(Math.round(((rgb >> 8) & 0xFF) * factor), 0, 255);
        int b = Math.clamp(Math.round((rgb & 0xFF) * factor), 0, 255);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
