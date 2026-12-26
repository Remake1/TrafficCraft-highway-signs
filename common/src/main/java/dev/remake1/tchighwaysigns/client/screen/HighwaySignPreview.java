package dev.remake1.tchighwaysigns.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;

import dev.remake1.tchighwaysigns.client.HighwaySymbolRenderer;
import dev.remake1.tchighwaysigns.client.HighwaySymbols;
import dev.remake1.tchighwaysigns.client.ber.HighwaySignBlockEntityRenderer;
import dev.remake1.tchighwaysigns.data.HighwayArrow;
import dev.remake1.tchighwaysigns.data.HighwaySignData;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.ArrowLayout;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.LineLayout;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.SymbolRun;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.TextRun;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Draws highway signs on screens, using the same layout as the in-world renderer. */
final class HighwaySignPreview {

    private HighwaySignPreview() {}

    /**
     * @param x Left edge of the sign on screen.
     * @param y Top edge of the sign on screen.
     */
    static void draw(GuiGraphics graphics, Font font, HighwaySignData data, int x, int y, float pixelsPerBlock) {
        final int w = Math.round(data.getWidth() * pixelsPerBlock);
        final int h = Math.round(data.getHeight() * pixelsPerBlock);
        final int textColor = data.getTextColor();

        graphics.fill(x, y, x + w, y + h, data.getBackgroundColor());
        final int b = data.hasBorder() ? Math.max(1, Math.round(pixelsPerBlock * HighwaySignLayout.BORDER_WIDTH)) : 0;
        if (data.hasBorder()) {
            graphics.fill(x, y, x + w, y + b, textColor);
            graphics.fill(x, y + h - b, x + w, y + h, textColor);
            graphics.fill(x, y, x + b, y + h, textColor);
            graphics.fill(x + w - b, y, x + w, y + h, textColor);
        }

        HighwaySignLayout layout = HighwaySignLayout.compute(data, font.getSplitter()::stringWidth, font.lineHeight, HighwaySymbols::get);
        for (LineLayout line : layout.getLines()) {
            final int lineColor = line.color();
            if (line.hasHighlight()) {
                // Rounding must not leave a gap between the border and a band at the bottom of the sign.
                final float innerBottom = data.getHeight() - (data.hasBorder() ? HighwaySignLayout.BORDER_WIDTH : 0);
                final int boxBottom = line.boxY1() > innerBottom - 0.001f ? y + h - b : Math.round(y + line.boxY1() * pixelsPerBlock);
                graphics.fill(
                    Math.round(x + line.boxX0() * pixelsPerBlock), Math.round(y + line.boxY0() * pixelsPerBlock),
                    Math.round(x + line.boxX1() * pixelsPerBlock), boxBottom,
                    line.highlightColor()
                );
            }

            for (TextRun text : line.texts()) {
                graphics.pose().pushPose();
                graphics.pose().translate(x + text.x() * pixelsPerBlock, y + line.textY() * pixelsPerBlock, 0);
                float s = line.textScale() * pixelsPerBlock;
                graphics.pose().scale(s, s, 1);
                graphics.drawString(font, text.text(), 0, 0, lineColor, false);
                graphics.pose().popPose();
            }

            for (SymbolRun symbol : line.symbols()) {
                graphics.pose().pushPose();
                graphics.pose().translate(x, y, 0);
                graphics.pose().scale(pixelsPerBlock, pixelsPerBlock, 1);
                HighwaySymbolRenderer.drawInGui(graphics, font, symbol, lineColor);
                graphics.pose().popPose();
            }

            if (line.hasArrow()) {
                drawArrow(graphics, x, y, pixelsPerBlock, line.arrow(), line.arrowX(), line.arrowY(), line.arrowSize(), line.arrowColor());
            }
        }

        for (ArrowLayout lane : layout.getLaneArrows()) {
            drawArrow(graphics, x, y, pixelsPerBlock, lane.arrow(), lane.x(), lane.y(), lane.size(), textColor);
        }
    }

    /**
     * @param x Left edge of the sign on screen.
     * @param y Top edge of the sign on screen.
     * @param ax Left edge of the arrow in layout (block) coordinates.
     * @param ay Top edge of the arrow in layout (block) coordinates.
     */
    private static void drawArrow(GuiGraphics graphics, int x, int y, float pixelsPerBlock, HighwayArrow arrow, float ax, float ay, float size, int color) {
        final int cell = 32;
        final int atlasWidth = cell * HighwayArrow.ATLAS_COLUMNS;
        final int atlasHeight = cell * HighwayArrow.ATLAS_ROWS;
        graphics.pose().pushPose();
        graphics.pose().translate(x + ax * pixelsPerBlock, y + ay * pixelsPerBlock, 0);
        float s = size * pixelsPerBlock / cell;
        graphics.pose().scale(s, s, 1);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(((color >> 16) & 0xFF) / 255.0f, ((color >> 8) & 0xFF) / 255.0f, (color & 0xFF) / 255.0f, 1.0f);
        graphics.blit(HighwaySignBlockEntityRenderer.ARROWS_TEXTURE, 0, 0, cell, cell, arrow.getU0() * atlasWidth, arrow.getV0() * atlasHeight, cell, cell, atlasWidth, atlasHeight);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }
}
