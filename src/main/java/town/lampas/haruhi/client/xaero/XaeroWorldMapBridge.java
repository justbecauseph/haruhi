package town.lampas.haruhi.client.xaero;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.NoSuchElementException;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import town.lampas.haruhi.network.NpcMarkersPayload;
import xaero.lib.client.graphics.XaeroBufferProvider;
import xaero.lib.client.graphics.util.ImmediateRenderUtil;
import xaero.lib.client.gui.widget.Tooltip;
import xaero.map.MapProcessor;
import xaero.map.WorldMap;
import xaero.map.WorldMapSession;
import xaero.map.element.MapElementGraphics;
import xaero.map.element.render.ElementReader;
import xaero.map.element.render.ElementRenderInfo;
import xaero.map.element.render.ElementRenderLocation;
import xaero.map.element.render.ElementRenderProvider;
import xaero.map.element.render.ElementRenderer;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;
import xaero.map.gui.GuiMap;
import xaero.map.region.MapRegion;
import xaero.map.region.MapTileChunk;
import xaero.map.region.texture.LeafRegionTexture;
import xaero.map.world.MapDimension;
import xaero.map.world.MapWorld;

/**
 * Registers Haruhi's NPC marker renderer with Xaero's World Map when {@link GuiMap} initializes.
 * Loaded only when {@code xaeroworldmap} is present.
 */
final class XaeroWorldMapBridge {
    private static final int RENDER_ORDER = 120;
    private static final int INTERACTION_HALF = 9;
    private static final int RENDER_HALF = 10;
    private static boolean registered;

    private XaeroWorldMapBridge() {}

    static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof GuiMap && !registered && WorldMap.mapElementRenderHandler != null) {
                WorldMap.mapElementRenderHandler.add(new NpcWorldMapRenderer());
                registered = true;
            }
        });
    }

    private static boolean isExplored(Context context, double x, double z) {
        MapDimension mapDimension = context.mapDimension;
        if (mapDimension == null) {
            return false;
        }
        NpcMarkerStyle.WorldMapCell cell = NpcMarkerStyle.worldMapCell(x, z);
        MapRegion region = mapDimension
                .getLayeredMapRegions()
                .getLeaf(context.caveLayer, cell.regionX(), cell.regionZ());
        if (region == null || !region.hasHadTerrain()) {
            return false;
        }
        MapTileChunk tileChunk = region.getChunk(cell.tileChunkX(), cell.tileChunkZ());
        if (tileChunk == null || !tileChunk.hasHadTerrain()) {
            return false;
        }
        LeafRegionTexture texture = tileChunk.getLeafTexture();
        if (texture == null) {
            return false;
        }
        if (texture.getHeight(cell.localX(), cell.localZ()) != Short.MAX_VALUE) {
            return true;
        }
        int bx = cell.chunkBaseX();
        int bz = cell.chunkBaseZ();
        return texture.getHeight(bx, bz) != Short.MAX_VALUE
                || texture.getHeight(bx + 15, bz) != Short.MAX_VALUE
                || texture.getHeight(bx, bz + 15) != Short.MAX_VALUE
                || texture.getHeight(bx + 15, bz + 15) != Short.MAX_VALUE
                || texture.getHeight(bx + 8, bz + 8) != Short.MAX_VALUE;
    }

    private static final class Context {
        @Nullable Identifier dimension;
        @Nullable MapDimension mapDimension;
        int caveLayer = Integer.MAX_VALUE;
        double scale;
        boolean cave;
        double cameraY;
    }

    private static final class Provider extends ElementRenderProvider<NpcMarkerStyle.ResolvedMarker, Context> {
        private List<NpcMarkerStyle.ResolvedMarker> markers = List.of();
        private int index;

        @Override
        public void begin(ElementRenderLocation location, Context context) {
            if (!NpcMapMarkers.isEnabled()
                    || !NpcMarkerStyle.visibleAtWorldMapZoom(context.scale)
                    || context.mapDimension == null) {
                markers = List.of();
            } else {
                markers = NpcMapMarkers.markersForDimension(context.dimension);
            }
            index = 0;
        }

        @Override
        public boolean hasNext(ElementRenderLocation location, Context context) {
            return index < markers.size();
        }

        @Override
        public NpcMarkerStyle.ResolvedMarker getNext(ElementRenderLocation location, Context context) {
            if (index >= markers.size()) {
                throw new NoSuchElementException();
            }
            return markers.get(index++);
        }

        @Override
        public void end(ElementRenderLocation location, Context context) {
            markers = List.of();
            index = 0;
        }
    }

    private static final class Reader
            extends ElementReader<NpcMarkerStyle.ResolvedMarker, Context, NpcWorldMapRenderer> {
        @Override
        public boolean isHidden(NpcMarkerStyle.ResolvedMarker marker, Context context) {
            NpcMarkersPayload.Entry entry = marker.entry();
            return !NpcMapMarkers.isEnabled()
                    || !NpcMarkerStyle.visibleAtWorldMapZoom(context.scale)
                    || !NpcMarkerStyle.visibleInCave(context.cave, entry.y(), context.cameraY)
                    || !isExplored(context, entry.x(), entry.z());
        }

        @Override
        public double getRenderX(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return marker.entry().x();
        }

        @Override
        public double getRenderY(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return marker.entry().y();
        }

        @Override
        public double getRenderZ(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return marker.entry().z();
        }

        @Override
        public boolean hasYCoordinate() {
            return true;
        }

        @Override
        public int getInteractionBoxLeft(
                NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return -INTERACTION_HALF;
        }

        @Override
        public int getInteractionBoxRight(
                NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return INTERACTION_HALF;
        }

        @Override
        public int getInteractionBoxTop(
                NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return -INTERACTION_HALF;
        }

        @Override
        public int getInteractionBoxBottom(
                NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return INTERACTION_HALF;
        }

        @Override
        public int getRenderBoxLeft(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return -RENDER_HALF;
        }

        @Override
        public int getRenderBoxRight(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return RENDER_HALF;
        }

        @Override
        public int getRenderBoxTop(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return -RENDER_HALF;
        }

        @Override
        public int getRenderBoxBottom(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return RENDER_HALF;
        }

        @Override
        public int getLeftSideLength(NpcMarkerStyle.ResolvedMarker marker, Minecraft minecraft) {
            return 0;
        }

        @Override
        public String getMenuName(NpcMarkerStyle.ResolvedMarker marker) {
            return marker.entry().label().getString();
        }

        @Override
        public String getFilterName(NpcMarkerStyle.ResolvedMarker marker) {
            return marker.entry().label().getString();
        }

        @Override
        public int getMenuTextFillLeftPadding(NpcMarkerStyle.ResolvedMarker marker) {
            return 0;
        }

        @Override
        public int getRightClickTitleBackgroundColor(NpcMarkerStyle.ResolvedMarker marker) {
            return NpcMarkerStyle.opaqueColor(marker.entry().color());
        }

        @Override
        public boolean shouldScaleBoxWithOptionalScale() {
            return true;
        }

        @Override
        public boolean isInteractable(ElementRenderLocation location, NpcMarkerStyle.ResolvedMarker marker) {
            return location == ElementRenderLocation.WORLD_MAP;
        }

        @Override
        public Tooltip getTooltip(NpcMarkerStyle.ResolvedMarker marker, Context context, boolean hovered) {
            return new Tooltip(marker.entry().label());
        }
    }

    private static final class NpcWorldMapRenderer
            extends ElementRenderer<NpcMarkerStyle.ResolvedMarker, Context, NpcWorldMapRenderer> {
        private NpcWorldMapRenderer() {
            super(new Context(), new Provider(), new Reader());
        }

        @Override
        public int getOrder() {
            return RENDER_ORDER;
        }

        @Override
        public boolean shouldBeDimScaled() {
            return false;
        }

        @Override
        public boolean shouldRender(ElementRenderLocation location, boolean menu) {
            return !menu && NpcMapMarkers.isEnabled() && location == ElementRenderLocation.WORLD_MAP;
        }

        @Override
        public void preRender(
                ElementRenderInfo renderInfo,
                XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider renderers,
                boolean menu) {
            context.dimension = renderInfo.mapDimension == null ? null : renderInfo.mapDimension.identifier();
            context.scale = renderInfo.scale;
            context.cave = renderInfo.cave;
            context.cameraY = renderInfo.renderEntityPos == null ? 0.0 : renderInfo.renderEntityPos.y;
            WorldMapSession session = WorldMapSession.getCurrentSession();
            MapProcessor processor = (session != null && session.isUsable()) ? session.getMapProcessor() : null;
            if (processor != null) {
                context.caveLayer = processor.getCurrentCaveLayer();
                MapWorld mapWorld = processor.getMapWorld();
                context.mapDimension = (mapWorld == null || renderInfo.mapDimension == null)
                        ? null
                        : mapWorld.getDimension(renderInfo.mapDimension);
            } else {
                context.caveLayer = Integer.MAX_VALUE;
                context.mapDimension = null;
            }
        }

        @Override
        public void postRender(
                ElementRenderInfo renderInfo,
                XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider renderers,
                boolean menu) {
            context.mapDimension = null;
        }

        @Override
        public void renderElementShadow(
                NpcMarkerStyle.ResolvedMarker marker,
                boolean hovered,
                float scale,
                double offsetX,
                double offsetZ,
                ElementRenderInfo renderInfo,
                MapElementGraphics graphics,
                XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider renderers) {}

        @Override
        public boolean renderElement(
                NpcMarkerStyle.ResolvedMarker marker,
                boolean hovered,
                double depth,
                float scale,
                double offsetX,
                double offsetZ,
                ElementRenderInfo renderInfo,
                MapElementGraphics graphics,
                XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider renderers) {
            PoseStack pose = graphics.pose();
            pose.pushPose();
            try {
                pose.translate(offsetX, offsetZ, 0.0);
                pose.scale(scale, scale, 1.0F);
                NpcMarkerStyle.ResolvedIcon icon = marker.icon();
                int outlineColor = hovered ? NpcMarkerStyle.HOVER_OUTLINE_COLOR : NpcMarkerStyle.OUTER_SHADOW_COLOR;
                switch (icon.kind()) {
                    case CUSTOM_ICON -> {
                        drawBadgeFrame(graphics, outlineColor, icon.argbBorder(), true);
                        graphics.blit(icon.texture(), -7, -7, 0, 1, 14, 14, 1, 0, 1, RenderPipelines.GUI_TEXTURED);
                    }
                    case ITEM_ICON -> {
                        TextureAtlasSprite sprite =
                                icon.itemId() == null ? null : NpcMapMarkers.itemSprite(icon.itemId());
                        if (sprite != null) {
                            drawBadgeFrame(graphics, outlineColor, icon.argbBorder(), true);
                            blitSpriteUpright(graphics, sprite, -7, -7, 14, 14);
                        } else {
                            drawPin(graphics, marker, outlineColor, icon.argbBorder());
                        }
                    }
                    case PORTRAIT -> {
                        drawBadgeFrame(graphics, outlineColor, icon.argbBorder(), false);
                        graphics.blit(icon.texture(), -7, -7, 0, 1, 14, 14, 1, 0, 1, RenderPipelines.GUI_TEXTURED);
                    }
                    case HUMANOID_FACE -> {
                        drawBadgeFrame(graphics, outlineColor, icon.argbBorder(), false);
                        graphics.blit(icon.texture(), -7, -7, 8, 16, 14, 14, 16, 8, 64, RenderPipelines.GUI_TEXTURED);
                        graphics.blit(
                                icon.texture(), -7, -7, 40, 16, 14, 14, 48, 8, 64, RenderPipelines.GUI_TEXTURED);
                    }
                    case PIN -> drawPin(graphics, marker, outlineColor, icon.argbBorder());
                }
            } finally {
                pose.popPose();
            }
            return true;
        }

        private static void drawBadgeFrame(
                MapElementGraphics graphics, int outlineColor, int borderColor, boolean backdrop) {
            graphics.fill(-9, -9, 9, 9, outlineColor);
            graphics.fill(-8, -8, 8, 8, borderColor);
            if (backdrop) {
                graphics.fill(-7, -7, 7, 7, NpcMarkerStyle.ICON_BACKDROP_COLOR);
            }
        }

        private static void drawPin(
                MapElementGraphics graphics,
                NpcMarkerStyle.ResolvedMarker marker,
                int outlineColor,
                int borderColor) {
            graphics.fill(-8, -8, 8, 8, outlineColor);
            graphics.fill(-7, -7, 7, 7, borderColor);
            graphics.fill(-5, -5, 5, 5, NpcMarkerStyle.darken(marker.entry().color(), 0.55F));
            graphics.fill(-2, -2, 2, 2, NpcMarkerStyle.PIN_CENTER_COLOR);
        }

        /**
         * World Map's {@code MapElementGraphics.blit(TextureAtlasSprite, ...)} passes {@code (v0, v1)}, which inverts
         * sprites vertically under {@code ImmediateRenderUtil.texturedRect}; passing {@code (v1, v0)} draws upright.
         */
        private static void blitSpriteUpright(
                MapElementGraphics graphics, TextureAtlasSprite sprite, int x, int y, int width, int height) {
            AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(sprite.atlasLocation());
            if (texture == null) {
                return;
            }
            graphics.flush();
            ImmediateRenderUtil.texturedRect(
                    graphics.pose(),
                    x,
                    y,
                    sprite.getU0(),
                    sprite.getV1(),
                    width,
                    height,
                    sprite.getU1(),
                    sprite.getV0(),
                    1.0F,
                    RenderPipelines.GUI_TEXTURED,
                    new PreparedRenderType.Texture("Sampler0", texture.getTextureView(), texture.getSampler()));
        }
    }
}
