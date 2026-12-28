package dev.remake1.tchighwaysigns.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;

import dev.remake1.tchighwaysigns.HighwaySigns;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * White icons for the buttons of the highway sign editor. The order matches the cells of
 * {@code textures/gui/highway_sign_editor_icons.png} ({@value #COLUMNS} x {@value #ROWS} cells).
 */
enum EditorIcon {
    DONE,
    CANCEL,
    COPY,
    PASTE,
    TEMPLATES,
    SYMBOLS,
    UP,
    DOWN,
    REMOVE,
    ALIGN_LEFT,
    ALIGN_CENTER,
    ALIGN_RIGHT,
    STICK_TO_BOTTOM,
    /** A letter above an empty bar, which can be filled with a color. */
    TEXT_COLOR,
    /** A letter in an empty box, which can be filled with a color. */
    HIGHLIGHT,
    ARROW_LEFT_EDGE,
    ARROW_RIGHT_EDGE,
    ARROW_LEFT_OF_TEXT,
    ARROW_RIGHT_OF_TEXT,
    PLUS,
    MINUS,
    ROUNDED_CORNERS;

    static final int SIZE = 12;

    private static final int COLUMNS = 8;
    private static final int ROWS = 3;
    private static final int SHADOW_BRIGHTNESS = 0x30;
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(HighwaySigns.MOD_ID, "textures/gui/highway_sign_editor_icons.png");

    /** @param color The color of the icon (alpha is ignored). */
    void draw(GuiGraphics graphics, int x, int y, int color) {
        RenderSystem.enableBlend();
        graphics.setColor(((color >> 16) & 0xFF) / 255.0f, ((color >> 8) & 0xFF) / 255.0f, (color & 0xFF) / 255.0f, 1.0f);
        graphics.blit(TEXTURE, x, y, (ordinal() % COLUMNS) * SIZE, (ordinal() / COLUMNS) * SIZE, SIZE, SIZE, COLUMNS * SIZE, ROWS * SIZE);
        graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
    }

    void drawWithShadow(GuiGraphics graphics, int x, int y, int color) {
        draw(graphics, x + 1, y + 1, SHADOW_BRIGHTNESS << 16 | SHADOW_BRIGHTNESS << 8 | SHADOW_BRIGHTNESS);
        draw(graphics, x, y, color);
    }
}
