package dev.remake1.tchighwaysigns.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import dev.remake1.tchighwaysigns.client.HighwaySignTemplates;
import dev.remake1.tchighwaysigns.data.HighwaySignData;
import dev.remake1.tchighwaysigns.data.HighwaySignTemplate;
import dev.remake1.tchighwaysigns.data.HighwaySymbol;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Shows all sign templates of a category. Opened on top of the sign editor and returns to it when a template is
 * clicked or the screen is closed.
 */
public class TemplatePickerScreen extends Screen {

    private static final String KEY = "gui.tchighwaysigns.template_picker.";

    private static final int CONTENT_WIDTH = 300;
    private static final int GRID_TOP = 18;
    private static final int CATEGORY_WIDTH = 68;
    private static final int CATEGORY_HEIGHT = 18;
    private static final int CATEGORY_STEP = CATEGORY_HEIGHT + 2;
    private static final int COLUMNS = 2;
    private static final int CELL_STEP_X = (CONTENT_WIDTH - CATEGORY_WIDTH) / COLUMNS;
    private static final int CELL_WIDTH = CELL_STEP_X - 4;
    private static final int CELL_HEIGHT = 58;
    private static final int CELL_STEP_Y = CELL_HEIGHT + 3;
    private static final int CELL_PADDING = 4;
    private static final int CELL_NAME_HEIGHT = 11;
    private static final float MAX_PIXELS_PER_BLOCK = 24.0f;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int HINT_COLOR = 0xFFA0A0A0;

    /** The category shown when the picker is opened, so that similar signs can be placed quickly one after another. */
    private static String lastCategory = "";

    private final Screen parent;
    private final Consumer<HighwaySignData> onPicked;

    private final List<Button> categoryButtons = new ArrayList<>();
    private final List<Button> cells = new ArrayList<>();
    private int scrollCategory = 0;
    private int scrollRow = 0;
    private ScrollBar scrollBar;

    /**
     * @param parent The screen to return to.
     * @param onPicked Receives a copy of the picked template.
     */
    public TemplatePickerScreen(Screen parent, Consumer<HighwaySignData> onPicked) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
        this.onPicked = onPicked;
    }

    public Screen getParent() {
        return parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return (width - CONTENT_WIDTH) / 2;
    }

    private int visibleCategories() {
        return Math.max(1, (height - 28 - GRID_TOP) / CATEGORY_STEP);
    }

    private int visibleRows() {
        return Math.max(1, (height - 28 - GRID_TOP) / CELL_STEP_Y);
    }

    private int rowCount() {
        return (cells.size() + COLUMNS - 1) / COLUMNS;
    }

    @Override
    protected void init() {
        categoryButtons.clear();
        cells.clear();

        final int left = left();
        final Map<String, List<HighwaySignTemplate>> templates = HighwaySignTemplates.getByCategory();
        if (!templates.containsKey(lastCategory)) {
            lastCategory = templates.keySet().stream().findFirst().orElse("");
        }

        for (String category : templates.keySet()) {
            Button button = addRenderableWidget(Button.builder(Component.translatable(HighwaySymbol.getCategoryTranslationKey(category)), b -> {
                lastCategory = category;
                scrollRow = 0;
                rebuildWidgets();
            }).bounds(left, 0, CATEGORY_WIDTH - 4, CATEGORY_HEIGHT).build());
            button.active = !category.equals(lastCategory);
            categoryButtons.add(button);
        }

        for (HighwaySignTemplate template : templates.getOrDefault(lastCategory, List.of())) {
            cells.add(addRenderableWidget(new TemplateButton(left + CATEGORY_WIDTH + (cells.size() % COLUMNS) * CELL_STEP_X, template)));
        }

        // Right of the grid, partly in the margin of the screen.
        scrollBar = new ScrollBar(left + CONTENT_WIDTH - 2, GRID_TOP, visibleRows() * CELL_STEP_Y - (CELL_STEP_Y - CELL_HEIGHT), rowCount(), visibleRows(), this::scrollRows);
        scrollCategories(scrollCategory);
        scrollRows(scrollRow);

        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(left + CONTENT_WIDTH / 4, height - 24, CONTENT_WIDTH / 2, 20).build());
    }

    private void scrollCategories(int first) {
        scrollCategory = Math.max(0, Math.min(first, categoryButtons.size() - visibleCategories()));
        for (int i = 0; i < categoryButtons.size(); i++) {
            final int row = i - scrollCategory;
            categoryButtons.get(i).setY(GRID_TOP + row * CATEGORY_STEP);
            categoryButtons.get(i).visible = row >= 0 && row < visibleCategories();
        }
    }

    private void scrollRows(int first) {
        scrollRow = Math.max(0, Math.min(first, rowCount() - visibleRows()));
        for (int i = 0; i < cells.size(); i++) {
            final int row = i / COLUMNS - scrollRow;
            cells.get(i).setY(GRID_TOP + row * CELL_STEP_Y);
            cells.get(i).visible = row >= 0 && row < visibleRows();
        }
    }

    private void pick(HighwaySignTemplate template) {
        onPicked.accept(template.data().copy());
        onClose();
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public void tick() {
        super.tick();
        // Keep the parent alive, e.g. so that the sign editor still notices when its block is removed.
        parent.tick();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return scrollBar.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return scrollBar.mouseDragged(mouseY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        scrollBar.mouseReleased();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        final int step = (int)Math.signum(scrollY);
        if (mouseX < left() + CATEGORY_WIDTH) {
            scrollCategories(scrollCategory - step);
        } else {
            scrollRows(scrollRow - step);
        }
        return true;
    }

    /** Draws everything behind the widgets. {@link Screen#render} calls this before it draws the widgets. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 5, TEXT_COLOR);
        if (scrollBar.isVisible()) {
            Component scroll = Component.literal((scrollRow + 1) + "-" + (scrollRow + visibleRows()) + " / " + rowCount());
            graphics.drawString(font, scroll, left() + CONTENT_WIDTH - font.width(scroll), 5, HINT_COLOR);
        }
        scrollBar.render(graphics, scrollRow);
    }

    /** Shows a preview of a template with its name below. */
    private final class TemplateButton extends Button {

        private final HighwaySignData data;

        private TemplateButton(int x, HighwaySignTemplate template) {
            super(x, 0, CELL_WIDTH, CELL_HEIGHT, Component.translatable(template.getTranslationKey()), b -> pick(template), DEFAULT_NARRATION);
            this.data = template.data();
            setTooltip(Tooltip.create(Component.translatable(KEY + "template.tooltip", getMessage(), data.getWidth(), data.getHeight())));
        }

        /** Called by the button after its background was drawn. */
        @Override
        public void renderString(GuiGraphics graphics, Font font, int color) {
            final int previewWidth = CELL_WIDTH - 2 * CELL_PADDING;
            final int previewHeight = CELL_HEIGHT - 2 * CELL_PADDING - CELL_NAME_HEIGHT;
            final float scale = Math.min(MAX_PIXELS_PER_BLOCK, Math.min((float)previewWidth / data.getWidth(), (float)previewHeight / data.getHeight()));
            final int w = Math.round(data.getWidth() * scale);
            final int h = Math.round(data.getHeight() * scale);
            HighwaySignPreview.draw(graphics, font, data, getX() + (CELL_WIDTH - w) / 2, getY() + CELL_PADDING + (previewHeight - h) / 2, scale);
            renderScrollingString(graphics, font, getMessage(), getX() + CELL_PADDING, getY() + CELL_HEIGHT - CELL_PADDING - CELL_NAME_HEIGHT + 1,
                getX() + CELL_WIDTH - CELL_PADDING, getY() + CELL_HEIGHT - CELL_PADDING + 1, color);
        }
    }
}
