package dev.remake1.tchighwaysigns.client.ber;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.remake1.tchighwaysigns.HighwaySigns;
import dev.remake1.tchighwaysigns.block.HighwaySignBlock;
import dev.remake1.tchighwaysigns.block.entity.HighwaySignBlockEntity;
import dev.remake1.tchighwaysigns.client.HighwaySymbolRenderer;
import dev.remake1.tchighwaysigns.client.HighwaySymbols;
import dev.remake1.tchighwaysigns.config.ModClientConfig;
import dev.remake1.tchighwaysigns.data.HighwayArrow;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.ArrowLayout;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.LineLayout;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.SymbolRun;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.TextRun;
import dev.remake1.tchighwaysigns.data.RoundedCorners;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Renders text, symbols and arrows of a highway sign. The panel itself (background and border) is part of the baked
 * block model, so only the dynamic content is drawn here. The layout is cached in the block entity, so this
 * renderer does no text measuring per frame.
 */
public class HighwaySignBlockEntityRenderer implements BlockEntityRenderer<HighwaySignBlockEntity> {

    public static final ResourceLocation ARROWS_TEXTURE = ResourceLocation.fromNamespaceAndPath(HighwaySigns.MOD_ID, "textures/block/highway_sign/arrows.png");

    /** Distance of the front face from the block center. */
    private static final float FACE_OFFSET = 0.5f - (float)HighwaySignBlock.PANEL_THICKNESS / 16.0f;
    private static final float BOX_Z = 0.001f;
    private static final float TEXT_Z = 0.002f;
    private static final float ARROW_Z = 0.003f;
    /** Distance between a symbol and its label. */
    private static final float LABEL_OFFSET = 0.001f;
    /**
     * Added to the distance between two layers per squared block of camera distance. The precision of the depth buffer
     * decreases with the square of the distance, so layers with a fixed distance flicker when seen from far away.
     * Less than the polygon offset of the text, so boxes always stay behind the text.
     */
    private static final float OFFSET_PER_SQR_BLOCK = 3.0e-6f;
    private static final int DEFAULT_VIEW_DISTANCE = 96;

    private final Font font;

    public HighwaySignBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(HighwaySignBlockEntity blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = blockEntity.getBlockState();
        if (!(state.getBlock() instanceof HighwaySignBlock)) {
            return;
        }

        HighwaySignLayout layout = blockEntity.getLayout(font.getSplitter()::stringWidth, font.lineHeight, HighwaySymbols::get, HighwaySymbols.getVersion());
        if (layout.isEmpty()) {
            return;
        }

        Direction facing = state.getValue(HighwaySignBlock.FACING);

        poseStack.pushPose();
        // Local space: +X = right side of the sign (seen from the front), +Y = up, +Z = towards the viewer.
        poseStack.translate(0.5f, 0.5f, 0.5f);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        // Origin: top left corner of the front face. Layout coordinates point down, so y is negated below.
        poseStack.translate(-0.5f, layout.getHeight() - 0.5f, -FACE_OFFSET);

        final Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        final float distanceOffset = (float)blockEntity.getBlockPos().distToCenterSqr(camera) * OFFSET_PER_SQR_BLOCK;

        for (LineLayout line : layout.getLines()) {
            final int color = line.color();
            if (line.hasHighlight()) {
                renderBox(poseStack, bufferSource, line, BOX_Z + distanceOffset, packedLight);
            }

            for (TextRun text : line.texts()) {
                poseStack.pushPose();
                poseStack.translate(text.x(), -line.textY(), TEXT_Z);
                poseStack.scale(line.textScale(), -line.textScale(), line.textScale());
                font.drawInBatch(text.text(), 0, 0, color, false, poseStack.last().pose(), bufferSource, Font.DisplayMode.POLYGON_OFFSET, 0, packedLight);
                poseStack.popPose();
            }

            if (line.hasArrow()) {
                renderArrow(poseStack, bufferSource, line.arrow(), line.arrowX(), line.arrowY(), line.arrowSize(), line.arrowColor(), packedLight);
            }
        }

        // Lane arrows don't belong to a line, they always use the text color of the sign.
        final int signTextColor = blockEntity.getData().getTextColor();
        for (ArrowLayout lane : layout.getLaneArrows()) {
            renderArrow(poseStack, bufferSource, lane.arrow(), lane.x(), lane.y(), lane.size(), signTextColor, packedLight);
        }

        renderSymbols(layout, poseStack, bufferSource, distanceOffset, packedLight);

        poseStack.popPose();
    }

    /** Draws all icons first and all labels afterwards, so that each of them can be drawn in one batch. */
    private void renderSymbols(HighwaySignLayout layout, PoseStack poseStack, MultiBufferSource bufferSource, float distanceOffset, int packedLight) {
        if (layout.getLines().stream().allMatch(x -> x.symbols().isEmpty())) {
            return;
        }

        poseStack.pushPose();
        poseStack.scale(1, -1, 1);
        final RenderType renderType = RenderType.textPolygonOffset(InventoryMenu.BLOCK_ATLAS);
        for (LineLayout line : layout.getLines()) {
            for (SymbolRun symbol : line.symbols()) {
                HighwaySymbolRenderer.drawIcon(poseStack.last().pose(), bufferSource, renderType, symbol, line.color(), TEXT_Z, packedLight);
            }
        }

        // Icons and labels have the same polygon offset, so only their distance keeps them apart.
        final float labelZ = TEXT_Z + LABEL_OFFSET + distanceOffset;
        for (LineLayout line : layout.getLines()) {
            for (SymbolRun symbol : line.symbols()) {
                HighwaySymbolRenderer.drawLabel(font, poseStack, bufferSource, Font.DisplayMode.POLYGON_OFFSET, symbol, labelZ, packedLight);
            }
        }
        poseStack.popPose();
    }

    /** Draws the colored box behind a line, using the white cell of the arrow atlas. Shaded like the sign panel. */
    private void renderBox(PoseStack poseStack, MultiBufferSource bufferSource, LineLayout line, float z, int packedLight) {
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(ARROWS_TEXTURE));
        PoseStack.Pose pose = poseStack.last();

        int color = line.highlightColor();
        float r = ((color >> 16) & 0xFF) / 255.0f;
        float g = ((color >> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;
        float u = HighwayArrow.WHITE_U;
        float v = HighwayArrow.WHITE_V;

        RoundedCorners.forEachQuadPoint(line.boxShape(), (x, y) -> vertex(consumer, pose, x, -y, z, u, v, r, g, b, packedLight));
    }

    /**
     * Draws an arrow with its top left corner at ({@code x}, {@code y}) in layout coordinates.
     * Uses the same render type as the text ({@link Font.DisplayMode#POLYGON_OFFSET}), so arrows are lit exactly
     * like the text: only by the lightmap, without the directional shading that darkens entity render types.
     */
    private void renderArrow(PoseStack poseStack, MultiBufferSource bufferSource, HighwayArrow arrow, float x, float y, float size, int color, int packedLight) {
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.textPolygonOffset(ARROWS_TEXTURE));
        PoseStack.Pose pose = poseStack.last();

        float r = ((color >> 16) & 0xFF) / 255.0f;
        float g = ((color >> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;

        float x0 = x;
        float x1 = x + size;
        float yTop = -y;
        float yBottom = -(y + size);
        float u0 = arrow.getU0();
        float u1 = arrow.getU1();
        float v0 = arrow.getV0();
        float v1 = arrow.getV1();

        textVertex(consumer, pose, x0, yTop, ARROW_Z, u0, v0, r, g, b, packedLight);
        textVertex(consumer, pose, x0, yBottom, ARROW_Z, u0, v1, r, g, b, packedLight);
        textVertex(consumer, pose, x1, yBottom, ARROW_Z, u1, v1, r, g, b, packedLight);
        textVertex(consumer, pose, x1, yTop, ARROW_Z, u1, v0, r, g, b, packedLight);
    }

    /** Vertex for text render types (format POSITION_COLOR_TEX_LIGHTMAP: no overlay, no normal). */
    private static void textVertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z, float u, float v, float r, float g, float b, int light) {
        consumer.addVertex(pose, x, y, z)
            .setColor(r, g, b, 1.0f)
            .setUv(u, v)
            .setLight(light);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z, float u, float v, float r, float g, float b, int light) {
        consumer.addVertex(pose, x, y, z)
            .setColor(r, g, b, 1.0f)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, 0, 0, 1);
    }

    @Override
    public boolean shouldRenderOffScreen(HighwaySignBlockEntity blockEntity) {
        // Large signs reach into neighbouring chunk sections. Without this the content disappears when the anchor's section is culled.
        return true;
    }

    /**
     * Used by NeoForge ({@code IBlockEntityRendererExtension#getRenderBoundingBox}) to frustum-cull the block entity renderer.
     * Not annotated with {@code @Override}, because the method does not exist in vanilla. The parameter is
     * {@link BlockEntity} (the erasure of the generic parameter), so that it overrides NeoForge's method at runtime.
     */
    public AABB getRenderBoundingBox(BlockEntity blockEntity) {
        if (blockEntity instanceof HighwaySignBlockEntity sign) {
            return sign.getSignBounds();
        }
        return new AABB(blockEntity.getBlockPos());
    }

    @Override
    public int getViewDistance() {
        try {
            return ModClientConfig.TEXT_RENDER_DISTANCE.get();
        } catch (Exception e) {
            return DEFAULT_VIEW_DISTANCE;
        }
    }
}
