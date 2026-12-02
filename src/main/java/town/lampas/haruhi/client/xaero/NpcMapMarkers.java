package town.lampas.haruhi.client.xaero;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import town.lampas.haruhi.Haruhi;
import town.lampas.haruhi.client.HaruhiClientKeys;
import town.lampas.haruhi.client.dialogue.DialogueClientConfig;
import town.lampas.haruhi.client.indicator.IndicatorClient;
import town.lampas.haruhi.client.indicator.IndicatorConfig;
import town.lampas.haruhi.client.npc.NpcLookAssets;
import town.lampas.haruhi.network.NpcMarkersPayload;

/**
 * Client-side store, icon cache, toggle keybind, and optional Xaero mod bridge loader for Haruhi NPC map markers.
 * Does not reference {@code xaero.*} classes directly so clients without Xaero installed load safely.
 */
public final class NpcMapMarkers {
    private static final String XAERO_MINIMAP_MOD_ID = "xaerominimap";
    private static final String XAERO_WORLD_MAP_MOD_ID = "xaeroworldmap";
    private static final String CONFIG_KEY = "xaero_npc_markers";

    private static volatile @Nullable NpcMarkersPayload currentPayload;
    private static volatile Map<Identifier, List<NpcMarkerStyle.ResolvedMarker>> markersByDimension = Map.of();
    private static final Map<Identifier, Optional<TextureAtlasSprite>> itemSpriteCache = new ConcurrentHashMap<>();
    private static volatile boolean enabled = true;
    private static @Nullable KeyMapping toggleKey;

    private NpcMapMarkers() {}

    public static void init() {
        enabled = IndicatorClient.config().xaeroNpcMarkers();
        ClientPlayNetworking.registerGlobalReceiver(NpcMarkersPayload.TYPE, (payload, context) -> context.client()
                .execute(() -> {
                    currentPayload = payload;
                    markersByDimension = NpcMarkerStyle.indexPayload(
                            payload, NpcLookAssets::resourceExists, NpcMapMarkers::itemExists);
                }));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            currentPayload = null;
            markersByDimension = Map.of();
            itemSpriteCache.clear();
        });
        ResourceLoader.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(
                        Haruhi.id("map_marker_icons"),
                        (ResourceManagerReloadListener) resources -> {
                            itemSpriteCache.clear();
                            NpcMarkersPayload payload = currentPayload;
                            if (payload != null) {
                                markersByDimension = NpcMarkerStyle.indexPayload(
                                        payload,
                                        id -> resources.getResource(id).isPresent(),
                                        NpcMapMarkers::itemExists);
                            }
                        });

        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.haruhi.map_markers",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                HaruhiClientKeys.CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(NpcMapMarkers::onEndTick);

        FabricLoader loader = FabricLoader.getInstance();
        if (loader.isModLoaded(XAERO_MINIMAP_MOD_ID)) {
            XaeroMinimapBridge.init();
        }
        if (loader.isModLoaded(XAERO_WORLD_MAP_MOD_ID)) {
            XaeroWorldMapBridge.init();
        }
    }

    static boolean itemExists(Identifier itemId) {
        return BuiltInRegistries.ITEM
                .getOptional(itemId)
                .filter(item -> item != Items.AIR)
                .isPresent();
    }

    static @Nullable TextureAtlasSprite itemSprite(Identifier itemId) {
        return itemSpriteCache.computeIfAbsent(itemId, NpcMapMarkers::resolveItemSprite).orElse(null);
    }

    private static Optional<TextureAtlasSprite> resolveItemSprite(Identifier itemId) {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(itemId).filter(found -> found != Items.AIR);
        if (item.isEmpty()) {
            return Optional.empty();
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getItemModelResolver() == null) {
            return Optional.empty();
        }
        ItemStackRenderState state = new ItemStackRenderState();
        minecraft.getItemModelResolver()
                .updateForTopItem(
                        state, new ItemStack(item.get()), ItemDisplayContext.GUI, minecraft.level, null, 0);
        Material.Baked material = state.pickParticleMaterial(RandomSource.create(0L));
        return material == null ? Optional.empty() : Optional.ofNullable(material.sprite());
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /** Returns pre-resolved markers for {@code dimension} with zero per-frame allocation. */
    static List<NpcMarkerStyle.ResolvedMarker> markersForDimension(@Nullable Identifier dimension) {
        if (dimension == null) {
            return List.of();
        }
        return markersByDimension.getOrDefault(dimension, List.of());
    }

    private static void onEndTick(Minecraft minecraft) {
        if (toggleKey == null) {
            return;
        }
        while (toggleKey.consumeClick()) {
            enabled = !enabled;
            Path configFile = FabricLoader.getInstance().getConfigDir().resolve(DialogueClientConfig.FILE_NAME);
            IndicatorConfig.writeBooleanOption(configFile, CONFIG_KEY, enabled);
            if (minecraft.player != null) {
                minecraft.player.sendOverlayMessage(Component.translatable(
                        enabled ? "message.haruhi.map_markers.on" : "message.haruhi.map_markers.off"));
            }
        }
    }
}
