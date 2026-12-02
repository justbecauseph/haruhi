package town.lampas.haruhi.npc;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import town.lampas.haruhi.api.HaruhiServices;
import town.lampas.haruhi.content.model.ContentBundle;

/**
 * Owned by the npc component. Registers the NPC entity type and its attributes, the {@link NpcControl} with
 * {@link town.lampas.haruhi.api.HaruhiServices#setNpc}, the {@code /haruhi npc} commands, persistent NPC locations for
 * map markers, and the activation listener that refreshes every loaded NPC when a content revision activates.
 * Interaction lives on the entity.
 */
public final class NpcModule {
    /** The running server, so an activation can reach the loaded NPCs. Set from SERVER_STARTING, cleared at SERVER_STOPPED. */
    private static volatile @Nullable MinecraftServer server;

    private static final NpcMarkerSync.Coalescer MARKER_SYNC_COALESCER = new NpcMarkerSync.Coalescer();

    private NpcModule() {}

    public static void init() {
        NpcEntities.register();
        HaruhiServices.setNpc(new NpcControlImpl());
        ServerLevelEvents.LOAD.register((srv, level) -> NpcLocations.of(level));
        ServerLifecycleEvents.SERVER_STARTING.register(started -> server = started);
        ServerLifecycleEvents.SERVER_STOPPED.register(stopped -> {
            server = null;
            MARKER_SYNC_COALESCER.reset();
        });
        ServerTickEvents.END_SERVER_TICK.register(NpcModule::onEndServerTick);
        HaruhiServices.content().addActivationListener(bundle -> {
            refreshLoadedNpcs(bundle);
            syncMarkersNow(server, bundle);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, srv) -> NpcMarkerSync.syncPlayer(handler.player));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(
                (player, origin, destination) -> NpcMarkerSync.syncPlayer(player));
        ServerPlayerEvents.AFTER_RESPAWN.register(
                (oldPlayer, newPlayer, alive) -> NpcMarkerSync.syncPlayer(newPlayer));
        CommandRegistrationCallback.EVENT.register(NpcCommands::register);
    }

    static void markMarkersDirty() {
        MARKER_SYNC_COALESCER.markDirty();
    }

    static void syncMarkersNow(@Nullable MinecraftServer srv) {
        syncMarkersNow(srv, HaruhiServices.content().active());
    }

    static void syncMarkersNow(@Nullable MinecraftServer srv, ContentBundle bundle) {
        NpcMarkerSync.syncAll(srv, bundle);
        MARKER_SYNC_COALESCER.markSyncedNow();
    }

    static void flushMarkersIfDirty(@Nullable MinecraftServer srv) {
        if (MARKER_SYNC_COALESCER.isDirty()) {
            syncMarkersNow(srv);
        }
    }

    private static void onEndServerTick(MinecraftServer srv) {
        if (MARKER_SYNC_COALESCER.tick()) {
            NpcMarkerSync.syncAll(srv, HaruhiServices.content().active());
        }
    }

    private static void refreshLoadedNpcs(ContentBundle bundle) {
        MinecraftServer running = server;
        if (running == null) {
            return;
        }
        for (ServerLevel level : running.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof NpcEntity npc) {
                    npc.refreshLook(bundle);
                }
            }
        }
    }
}
