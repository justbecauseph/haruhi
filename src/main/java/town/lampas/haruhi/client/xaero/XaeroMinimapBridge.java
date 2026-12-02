package town.lampas.haruhi.client.xaero;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.NoSuchElementException;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import town.lampas.haruhi.network.NpcMarkersPayload;
import xaero.common.HudMod;
import xaero.common.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;
import xaero.hud.minimap.Minimap;
import xaero.hud.minimap.element.render.MinimapElementGraphics;
import xaero.hud.minimap.element.render.MinimapElementReader;
import xaero.hud.minimap.element.render.MinimapElementRenderInfo;
import xaero.hud.minimap.element.render.MinimapElementRenderLocation;
import xaero.hud.minimap.element.render.MinimapElementRenderProvider;
import xaero.hud.minimap.element.render.MinimapElementRenderer;
import xaero.lib.client.graphics.XaeroBufferProvider;

/**
 * Registers Haruhi's NPC marker renderer with Xaero's Minimap once Xaero's over-map render handler is ready.
 * Loaded only when {@code xaerominimap} is present.
 */
final class XaeroMinimapBridge {
    private static final int RENDER_ORDER = 120;
    private static final int BOX_HALF = 7;
    private static boolean registered;

    private XaeroMinimapBridge() {}

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tryRegister());
    }

    private static void tryRegister() {
        if (registered) {
            return;
        }
        HudMod hudMod = HudMod.INSTANCE;
        if (hudMod == null) {
            return;
        }
        Minimap minimap = hudMod.getMinimap();
        if (minimap == null || minimap.getOverMapRendererHandler() == null) {
            return;
        }
        minimap.getOverMapRendererHandler().add(new NpcMinimapRenderer());
        registered = true;
    }

    private static final class Context {
        @Nullable Identifier dimension;
        boolean cave;
        boolean hasCameraPos;
        double cameraX;
        double cameraY;
        double cameraZ;
    }

    private static final class Provider extends MinimapElementRenderProvider<NpcMarkerStyle.ResolvedMarker, Context> {
        private List<NpcMarkerStyle.ResolvedMarker> markers = List.of();
        private int index;
        private NpcMarkerStyle.@Nullable ResolvedMarker nextMarker;

        @Override
        public void begin(MinimapElementRenderLocation location, Context context) {
            markers = NpcMapMarkers.markersForDimension(context.dimension);
            index = 0;
            advance(context);
        }

        @Override
        public boolean hasNext(MinimapElementRenderLocation location, Context context) {
            return nextMarker != null;
        }

        @Override
        public NpcMarkerStyle.ResolvedMarker getNext(MinimapElementRenderLocation location, Context context) {
            NpcMarkerStyle.ResolvedMarker current = nextMarker;
            if (current == null) {
                throw new NoSuchElementException();
            }
            advance(context);
            return current;
        }

        @Override
        public void end(MinimapElementRenderLocation location, Context context) {
            markers = List.of();
            index = 0;
            nextMarker = null;
        }

        private void advance(Context context) {
            nextMarker = null;
            while (index < markers.size()) {
                NpcMarkerStyle.ResolvedMarker candidate = markers.get(index++);
                NpcMarkersPayload.Entry entry = candidate.entry();
                if (!context.hasCameraPos
                        || NpcMarkerStyle.withinMinimapRange(entry.x(), entry.z(), context.cameraX, context.cameraZ)) {
                    nextMarker = candidate;
                    return;
                }
            }
        }
    }

    private static final class Reader extends MinimapElementReader<NpcMarkerStyle.ResolvedMarker, Context> {
        @Override
        public boolean isHidden(NpcMarkerStyle.ResolvedMarker marker, Context context) {
            return !NpcMapMarkers.isEnabled()
                    || !NpcMarkerStyle.visibleInCave(context.cave, marker.entry().y(), context.cameraY);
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
        public double getCoordinateScale(
                NpcMarkerStyle.ResolvedMarker marker, Context context, MinimapElementRenderInfo renderInfo) {
            return renderInfo.backgroundCoordinateScale;
        }

        @Override
        public boolean shouldScalePartialCoordinates(
                NpcMarkerStyle.ResolvedMarker marker, Context context, MinimapElementRenderInfo renderInfo) {
            return false;
        }

        @Override
        public int getInteractionBoxLeft(
                NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return -BOX_HALF;
        }

        @Override
        public int getInteractionBoxRight(
                NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return BOX_HALF;
        }

        @Override
        public int getInteractionBoxTop(
                NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return -BOX_HALF;
        }

        @Override
        public int getInteractionBoxBottom(
                NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return BOX_HALF;
        }

        @Override
        public int getRenderBoxLeft(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return -BOX_HALF;
        }

        @Override
        public int getRenderBoxRight(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return BOX_HALF;
        }

        @Override
        public int getRenderBoxTop(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return -BOX_HALF;
        }

        @Override
        public int getRenderBoxBottom(NpcMarkerStyle.ResolvedMarker marker, Context context, float partialTicks) {
            return BOX_HALF;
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
    }

    private static final class NpcMinimapRenderer
            extends MinimapElementRenderer<NpcMarkerStyle.ResolvedMarker, Context> {
        private NpcMinimapRenderer() {
            super(new Reader(), new Provider(), new Context());
        }

        @Override
        public int getOrder() {
            return RENDER_ORDER;
        }

        @Override
        public boolean shouldRender(MinimapElementRenderLocation location) {
            return NpcMapMarkers.isEnabled() && location == MinimapElementRenderLocation.OVER_MINIMAP;
        }

        @Override
        public void preRender(
                MinimapElementRenderInfo renderInfo,
                XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider renderers) {
            context.dimension = renderInfo.mapDimension == null ? null : renderInfo.mapDimension.identifier();
            context.cave = renderInfo.cave;
            if (renderInfo.renderEntityPos != null) {
                context.hasCameraPos = true;
                context.cameraX = renderInfo.renderEntityPos.x;
                context.cameraY = renderInfo.renderEntityPos.y;
                context.cameraZ = renderInfo.renderEntityPos.z;
            } else {
                context.hasCameraPos = false;
                context.cameraX = 0.0;
                context.cameraY = 0.0;
                context.cameraZ = 0.0;
            }
        }

        @Override
        public void postRender(
                MinimapElementRenderInfo renderInfo,
                XaeroBufferProvider buffers,
                MultiTextureRenderTypeRendererProvider renderers) {}

        @Override
        public boolean renderElement(
                NpcMarkerStyle.ResolvedMarker marker,
                boolean hovered,
                boolean outOfBounds,
                double depth,
                float scale,
                double partialX,
                double partialY,
                MinimapElementRenderInfo renderInfo,
                MinimapElementGraphics graphics,
                XaeroBufferProvider buffers) {
            if (outOfBounds) {
                return false;
            }
            PoseStack pose = graphics.pose();
            pose.pushPose();
            try {
                pose.translate(partialX, partialY, 0.0);
                pose.scale(scale, scale, 1.0F);
                NpcMarkerStyle.ResolvedIcon icon = marker.icon();
                switch (icon.kind()) {
                    case CUSTOM_ICON -> {
                        drawBadgeFrame(graphics, icon.argbBorder(), true);
                        graphics.blit(icon.texture(), -5, -5, 0, 0, 10, 10, 1, 1, 1, RenderPipelines.GUI_TEXTURED);
                    }
                    case ITEM_ICON -> {
                        TextureAtlasSprite sprite =
                                icon.itemId() == null ? null : NpcMapMarkers.itemSprite(icon.itemId());
                        if (sprite != null) {
                            drawBadgeFrame(graphics, icon.argbBorder(), true);
                            graphics.blit(sprite, -5, -5, 10, 10, RenderPipelines.GUI_TEXTURED);
                        } else {
                            drawPin(graphics, marker, icon.argbBorder());
                        }
                    }
                    case PORTRAIT -> {
                        drawBadgeFrame(graphics, icon.argbBorder(), false);
                        graphics.blit(icon.texture(), -5, -5, 0, 0, 10, 10, 1, 1, 1, RenderPipelines.GUI_TEXTURED);
                    }
                    case HUMANOID_FACE -> {
                        drawBadgeFrame(graphics, icon.argbBorder(), false);
                        graphics.blit(icon.texture(), -5, -5, 8, 8, 10, 10, 16, 16, 64, RenderPipelines.GUI_TEXTURED);
                        graphics.blit(
                                icon.texture(), -5, -5, 40, 8, 10, 10, 48, 16, 64, RenderPipelines.GUI_TEXTURED);
                    }
                    case PIN -> drawPin(graphics, marker, icon.argbBorder());
                }
            } finally {
                pose.popPose();
            }
            return true;
        }

        private static void drawBadgeFrame(MinimapElementGraphics graphics, int borderColor, boolean backdrop) {
            graphics.fill(-7, -7, 7, 7, NpcMarkerStyle.OUTER_SHADOW_COLOR);
            graphics.fill(-6, -6, 6, 6, borderColor);
            if (backdrop) {
                graphics.fill(-5, -5, 5, 5, NpcMarkerStyle.ICON_BACKDROP_COLOR);
            }
        }

        private static void drawPin(
                MinimapElementGraphics graphics, NpcMarkerStyle.ResolvedMarker marker, int borderColor) {
            graphics.fill(-6, -6, 6, 6, NpcMarkerStyle.OUTER_SHADOW_COLOR);
            graphics.fill(-5, -5, 5, 5, borderColor);
            graphics.fill(-4, -4, 4, 4, NpcMarkerStyle.darken(marker.entry().color(), 0.55F));
            graphics.fill(-2, -2, 2, 2, NpcMarkerStyle.PIN_CENTER_COLOR);
        }
    }
}
