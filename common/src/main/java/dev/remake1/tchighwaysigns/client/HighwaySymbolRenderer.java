package dev.remake1.tchighwaysigns.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.remake1.tchighwaysigns.data.HighwaySignLayout.SymbolRun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Draws the symbols of highway signs, both in the world and in screens. The y axis of the pose must point down, like
 * in {@link dev.remake1.tchighwaysigns.data.HighwaySignLayout}.
 * <p>
 * All symbols are in the block atlas, so they share one render type. Draw all icons before the labels to keep them in
 * one batch.
 * </p>
 */
public final class HighwaySymbolRenderer {

    private HighwaySymbolRenderer() {}

    /** @param tintColor Only used by symbols that are tinted. */
    public static void drawIcon(Matrix4f pose, MultiBufferSource bufferSource, RenderType renderType, SymbolRun run, int tintColor, float z, int light) {
        final TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(run.texture());
        final VertexConsumer consumer = bufferSource.getBuffer(renderType);
        final int color = run.symbol().tint() ? tintColor : 0xFFFFFFFF;
        final float x0 = run.x();
        final float x1 = run.x() + run.width();

        if (run.cap() <= 0) {
            drawQuad(consumer, pose, sprite, run, x0, x1, 0, 1, z, color, light);
            return;
        }

        // The texture keeps its aspect ratio at the ends, only the part between them is stretched.
        final float textureWidth = run.height() * sprite.contents().width() / sprite.contents().height();
        final float capU = Math.min(0.5f, run.cap() / textureWidth);
        drawQuad(consumer, pose, sprite, run, x0, x0 + run.cap(), 0, capU, z, color, light);
        drawQuad(consumer, pose, sprite, run, x0 + run.cap(), x1 - run.cap(), capU, 1 - capU, z, color, light);
        drawQuad(consumer, pose, sprite, run, x1 - run.cap(), x1, 1 - capU, 1, z, color, light);
    }

    /** @param u0 Left edge of the used part of the sprite (0..1). */
    private static void drawQuad(VertexConsumer consumer, Matrix4f pose, TextureAtlasSprite sprite, SymbolRun run, float x0, float x1, float u0, float u1, float z, int color, int light) {
        final float y0 = run.y();
        final float y1 = run.y() + run.height();
        final float left = sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u0;
        final float right = sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u1;
        vertex(consumer, pose, x0, y0, z, left, sprite.getV0(), color, light);
        vertex(consumer, pose, x0, y1, z, left, sprite.getV1(), color, light);
        vertex(consumer, pose, x1, y1, z, right, sprite.getV1(), color, light);
        vertex(consumer, pose, x1, y0, z, right, sprite.getV0(), color, light);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose, float x, float y, float z, float u, float v, int color, int light) {
        consumer.vertex(pose, x, y, z)
            .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 0xFF)
            .uv(u, v)
            .uv2(light)
            .endVertex();
    }

    public static void drawLabel(Font font, PoseStack poseStack, MultiBufferSource bufferSource, Font.DisplayMode displayMode, SymbolRun run, float z, int light) {
        if (!run.hasLabel()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(run.labelX(), run.labelY(), z);
        poseStack.scale(run.labelScale(), run.labelScale(), 1);
        font.drawInBatch(run.label(), 0, 0, run.symbol().label().color(), false, poseStack.last().pose(), bufferSource, displayMode, 0, light);
        poseStack.popPose();
    }

    /** Draws a symbol including its label on a screen. */
    public static void drawInGui(GuiGraphics graphics, Font font, SymbolRun run, int tintColor) {
        drawIcon(graphics.pose().last().pose(), graphics.bufferSource(), RenderType.text(InventoryMenu.BLOCK_ATLAS), run, tintColor, 0, LightTexture.FULL_BRIGHT);
        graphics.flush();
        drawLabel(font, graphics.pose(), graphics.bufferSource(), Font.DisplayMode.NORMAL, run, 0, LightTexture.FULL_BRIGHT);
        graphics.flush();
    }
}
