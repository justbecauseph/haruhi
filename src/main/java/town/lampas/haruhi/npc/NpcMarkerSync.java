package town.lampas.haruhi.npc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import town.lampas.haruhi.api.HaruhiServices;
import town.lampas.haruhi.content.model.ContentBundle;
import town.lampas.haruhi.content.model.NpcMapMarker;
import town.lampas.haruhi.content.model.NpcProfile;
import town.lampas.haruhi.network.NpcMarkersPayload;

/**
 * Builds and sends {@link NpcMarkersPayload} to clients whenever NPC locations or the active content bundle change, or
 * when a player joins, changes dimensions, or respawns. Server thread only.
 */
public final class NpcMarkerSync {
    private NpcMarkerSync() {}

    public static NpcMarkersPayload payloadFor(MinecraftServer server, ContentBundle bundle) {
        List<NpcMarkersPayload.ProfileVisual> profiles = new ArrayList<>();
        Map<Identifier, Integer> profileIndices = new HashMap<>();
        List<Identifier> dimensions = new ArrayList<>();
        List<NpcMarkersPayload.Placement> placements = new ArrayList<>();

        for (ServerLevel level : server.getAllLevels()) {
            Identifier dimension = level.dimension().identifier();
            int dimensionIndex = -1;
            for (NpcLocations.Entry entry : NpcLocations.of(level).entries()) {
                NpcProfile profile = bundle.npcs().get(entry.profileId());
                if (profile == null || !profile.showOnMap()) {
                    continue;
                }
                if (dimensionIndex < 0) {
                    dimensionIndex = dimensions.size();
                    dimensions.add(dimension);
                }
                int profileIndex = profileIndices.computeIfAbsent(entry.profileId(), id -> {
                    NpcMapMarker marker = profile.mapMarker().orElseThrow();
                    Component label = marker.label().orElse(profile.name());
                    boolean humanoid = profile.model().isEmpty();
                    int index = profiles.size();
                    profiles.add(new NpcMarkersPayload.ProfileVisual(
                            id,
                            label,
                            profile.portrait(),
                            profile.texture(),
                            humanoid,
                            marker.rgbColor(),
                            marker.icon(),
                            marker.item()));
                    return index;
                });
                placements.add(new NpcMarkersPayload.Placement(
                        entry.uuid(), profileIndex, dimensionIndex, entry.x(), entry.y(), entry.z()));
            }
        }
        return new NpcMarkersPayload(profiles, dimensions, placements);
    }

    static void syncPlayer(ServerPlayer player) {
        syncPlayer(player, HaruhiServices.content().active());
    }

    static void syncPlayer(ServerPlayer player, ContentBundle bundle) {
        if (player.connection == null || !ServerPlayNetworking.canSend(player, NpcMarkersPayload.TYPE)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server != null) {
            ServerPlayNetworking.send(player, payloadFor(server, bundle));
        }
    }

    static void syncAll(@Nullable MinecraftServer server, ContentBundle bundle) {
        if (server == null) {
            return;
        }
        NpcMarkersPayload payload = null;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.connection == null || !ServerPlayNetworking.canSend(player, NpcMarkersPayload.TYPE)) {
                continue;
            }
            if (payload == null) {
                payload = payloadFor(server, bundle);
            }
            ServerPlayNetworking.send(player, payload);
        }
    }

    /** Coalesces bursty NPC location updates so server-wide marker broadcasts fire at most once per second. */
    static final class Coalescer {
        static final int INTERVAL_TICKS = 20;

        private boolean dirty;
        private int cooldownTicks;

        void markDirty() {
            dirty = true;
        }

        boolean isDirty() {
            return dirty;
        }

        /** Advances one server tick and returns true when callers should flush a full marker sync. */
        boolean tick() {
            if (cooldownTicks > 0) {
                cooldownTicks--;
            }
            if (dirty && cooldownTicks == 0) {
                dirty = false;
                cooldownTicks = INTERVAL_TICKS;
                return true;
            }
            return false;
        }

        void markSyncedNow() {
            dirty = false;
            cooldownTicks = INTERVAL_TICKS;
        }

        void reset() {
            dirty = false;
            cooldownTicks = 0;
        }
    }
}
