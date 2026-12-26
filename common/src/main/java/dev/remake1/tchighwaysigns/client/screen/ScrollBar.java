package dev.remake1.tchighwaysigns.client.screen;

import java.util.function.IntConsumer;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.gui.GuiGraphics;

/**
 * A vertical scroll bar for a grid that scrolls by whole rows. Hidden and not clickable if all rows are visible.
 * It is not a widget, so using it does not take the focus away from text boxes. The screen has to forward its mouse
 * events.
 */
final class ScrollBar {

    private static final int WIDTH = 4;
    private static final int BACKGROUND_COLOR = 0xFF202020;
    private static final int HANDLE_COLOR = 0xFFA0A0A0;
    private static final int DRAGGED_HANDLE_COLOR = 0xFFFFFFFF;

    private final int x;
    private final int top;
    private final int height;
    private final int rowCount;
    private final int visibleRows;
    private final IntConsumer scrollTo;
    private boolean dragging = false;

    /** @param scrollTo Receives the new first visible row, which can be out of range. */
    ScrollBar(int x, int top, int height, int rowCount, int visibleRows, IntConsumer scrollTo) {
        this.x = x;
        this.top = top;
        this.height = height;
        this.rowCount = rowCount;
        this.visibleRows = visibleRows;
        this.scrollTo = scrollTo;
    }

    boolean isVisible() {
        return rowCount > visibleRows;
    }

    void render(GuiGraphics graphics, int firstRow) {
        if (isVisible()) {
            graphics.fill(x, top, x + WIDTH, top + height, BACKGROUND_COLOR);
            graphics.fill(x, top + height * firstRow / rowCount, x + WIDTH, top + height * (firstRow + visibleRows) / rowCount,
                dragging ? DRAGGED_HANDLE_COLOR : HANDLE_COLOR);
        }
    }

    /** @return {@code true} if the scroll bar was clicked. */
    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !isVisible() || mouseX < x - 1 || mouseX >= x + WIDTH + 1 || mouseY < top || mouseY >= top + height) {
            return false;
        }
        dragging = true;
        drag(mouseY);
        return true;
    }

    /** @return {@code true} if the scroll bar is being dragged. */
    boolean mouseDragged(double mouseY) {
        if (dragging) {
            drag(mouseY);
        }
        return dragging;
    }

    void mouseReleased() {
        dragging = false;
    }

    /** Centers the handle at the mouse. */
    private void drag(double mouseY) {
        scrollTo.accept((int)Math.round((mouseY - top) / height * rowCount - visibleRows / 2.0));
    }
}
