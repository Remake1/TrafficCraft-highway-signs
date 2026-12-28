package dev.remake1.tchighwaysigns.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * A button of the highway sign editor. Its color shows what kind of action it triggers. It can show an icon or any
 * other graphic, the message is then only used by the narrator (unless {@link #iconWithText} is used).
 */
final class EditorButton extends Button {

    /** The button texture of Minecraft is multiplied with these colors, so that resource packs still apply. */
    enum Role {
        /** Changes a value of the sign. */
        SETTING(1.0f, 1.0f, 1.0f),
        /** Opens another screen or works with the whole sign, e.g. copy and paste. */
        TOOL(0.55f, 0.85f, 1.55f),
        /** Adds something or applies the changes. */
        CONFIRM(0.5f, 1.35f, 0.55f),
        /** Removes something or discards the changes. */
        DANGER(1.6f, 0.55f, 0.55f);

        private final float red;
        private final float green;
        private final float blue;

        private Role(float red, float green, float blue) {
            this.red = red;
            this.green = green;
            this.blue = blue;
        }
    }

    /** Draws the content of a button. */
    @FunctionalInterface
    interface Face {
        /** @param color The text color of the button, depends on whether it is active. */
        void draw(GuiGraphics graphics, EditorButton button, int color);
    }

    /** Same as those of normal buttons, which are private. */
    private static final WidgetSprites SPRITES = new WidgetSprites(
        ResourceLocation.withDefaultNamespace("widget/button"),
        ResourceLocation.withDefaultNamespace("widget/button_disabled"),
        ResourceLocation.withDefaultNamespace("widget/button_highlighted")
    );
    /** Not white, because that is the outline of hovered and focused buttons. */
    private static final int SELECTED_COLOR = 0xFFFFE04A;
    private static final int ACTIVE_TEXT_COLOR = 0xFFFFFF;
    private static final int INACTIVE_TEXT_COLOR = 0xA0A0A0;
    private static final int ICON_TEXT_GAP = 4;

    private final Role role;
    private Face face = null;
    private boolean selected = false;

    EditorButton(int x, int y, int width, int height, Role role, Component message, Runnable onPress) {
        super(x, y, width, height, message, b -> onPress.run(), DEFAULT_NARRATION);
        this.role = role;
    }

    EditorButton face(Face face) {
        this.face = face;
        return this;
    }

    EditorButton icon(EditorIcon icon) {
        return face((graphics, button, color) -> icon.drawWithShadow(graphics, button.iconX(), button.iconY(), color));
    }

    EditorButton iconWithText(EditorIcon icon) {
        return face((graphics, button, color) -> {
            final Font font = Minecraft.getInstance().font;
            final int x = button.getX() + (button.getWidth() - EditorIcon.SIZE - ICON_TEXT_GAP - font.width(button.getMessage())) / 2;
            icon.drawWithShadow(graphics, x, button.iconY(), color);
            graphics.drawString(font, button.getMessage(), x + EditorIcon.SIZE + ICON_TEXT_GAP, button.getY() + (button.getHeight() - 8) / 2, color);
        });
    }

    /** Marks this button as the current choice of a group, or as a setting that is on. */
    EditorButton selected(boolean selected) {
        this.selected = selected;
        return this;
    }

    EditorButton enabled(boolean enabled) {
        this.active = enabled;
        return this;
    }

    EditorButton tip(Component text) {
        setTooltip(Tooltip.create(text));
        return this;
    }

    /** @return Left edge of a centered icon. */
    int iconX() {
        return getX() + (getWidth() - EditorIcon.SIZE) / 2;
    }

    /** @return Top edge of a centered icon. */
    int iconY() {
        return getY() + (getHeight() - EditorIcon.SIZE) / 2;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        graphics.setColor(role.red, role.green, role.blue, 1.0f);
        graphics.blitSprite(SPRITES.get(active, isHoveredOrFocused()), getX(), getY(), getWidth(), getHeight());
        graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);

        if (selected) {
            graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), SELECTED_COLOR);
        }

        final int color = 0xFF000000 | (active ? ACTIVE_TEXT_COLOR : INACTIVE_TEXT_COLOR);
        if (face == null) {
            renderString(graphics, Minecraft.getInstance().font, color);
        } else {
            face.draw(graphics, this, color);
        }
    }
}
