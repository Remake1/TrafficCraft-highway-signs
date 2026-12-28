package dev.remake1.tchighwaysigns.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import dev.remake1.tchighwaysigns.client.HighwaySymbolRenderer;
import dev.remake1.tchighwaysigns.client.HighwaySymbols;
import dev.remake1.tchighwaysigns.data.HighwayArrow;
import dev.remake1.tchighwaysigns.data.HighwaySignData;
import dev.remake1.tchighwaysigns.data.HighwaySignLayout.SymbolRun;
import dev.remake1.tchighwaysigns.data.HighwaySignLine;
import dev.remake1.tchighwaysigns.data.HighwaySignText;
import dev.remake1.tchighwaysigns.data.HighwaySymbol;
import dev.remake1.tchighwaysigns.data.TextAlignment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Edits the text of one line of a highway sign and inserts symbols into it. Opened on top of the sign editor and
 * returns to it when closed. The line is only changed when "Done" is pressed.
 */
public class SymbolPickerScreen extends Screen {

    private static final String KEY = "gui.tchighwaysigns.symbol_picker.";

    private static final int CONTENT_WIDTH = 300;
    private static final int PREVIEW_TOP = 16;
    private static final int PREVIEW_BLOCKS = 8;
    private static final int PREVIEW_HEIGHT = 34;
    private static final int FIELDS_TOP = PREVIEW_TOP + PREVIEW_HEIGHT + 4;
    private static final int FIELD_HEIGHT = 16;
    private static final int NUMBER_WIDTH = 70;
    private static final int GRID_TOP = FIELDS_TOP + FIELD_HEIGHT + 6;
    private static final int CATEGORY_WIDTH = 64;
    private static final int CELL_WIDTH = 37;
    private static final int CELL_HEIGHT = 20;
    private static final int CELL_STEP_X = CELL_WIDTH + 2;
    private static final int CELL_STEP_Y = CELL_HEIGHT + 2;
    private static final int COLUMNS = (CONTENT_WIDTH - CATEGORY_WIDTH) / CELL_STEP_X;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int HINT_COLOR = 0xFFA0A0A0;
    private static final int ERROR_COLOR = 0xFFFF5555;

    private static record Cell(HighwaySymbol symbol, Button button, int row) {}
    private static record CategoryLabel(Component text, int row) {}

    private final Screen parent;
    private final HighwaySignLine line;
    /** A sign with only the edited line, in the style of the edited sign. */
    private final HighwaySignData preview;
    private final HighwaySignLine previewLine;

    private final List<Cell> cells = new ArrayList<>();
    private final List<CategoryLabel> categories = new ArrayList<>();
    private int rowCount = 0;
    private int visibleRows = 1;
    private int scrollRow = 0;
    private ScrollBar scrollBar;
    private boolean lineFull = false;

    private EditBox textBox;
    private EditBox numberBox;
    private String number = "";

    public SymbolPickerScreen(Screen parent, HighwaySignData sign, HighwaySignLine line) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
        this.line = line;
        this.preview = new HighwaySignData();
        this.previewLine = line.copy();
        preview.setSize(PREVIEW_BLOCKS, 1);
        preview.setBackgroundColor(sign.getBackgroundColor());
        preview.setTextColor(sign.getTextColor());
        preview.setFont(sign.getFont());
        preview.setBorder(false);
        previewLine.setAlignment(TextAlignment.CENTER);
        previewLine.setArrow(HighwayArrow.NONE);
        previewLine.setScale(HighwaySignLine.MAX_SCALE);
        previewLine.setStickToBottom(false);
        preview.getLines().add(previewLine);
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

    @Override
    protected void init() {
        final int left = left();

        textBox = new EditBox(font, left + 1, FIELDS_TOP + 1, CONTENT_WIDTH - NUMBER_WIDTH - 6, FIELD_HEIGHT - 2, Component.translatable(KEY + "text"));
        textBox.setMaxLength(HighwaySignLine.MAX_TEXT_LENGTH);
        textBox.setValue(previewLine.getText());
        textBox.setResponder(value -> {
            previewLine.setText(value);
            lineFull = false;
        });
        addRenderableWidget(textBox);

        numberBox = new EditBox(font, left + CONTENT_WIDTH - NUMBER_WIDTH + 1, FIELDS_TOP + 1, NUMBER_WIDTH - 2, FIELD_HEIGHT - 2, Component.translatable(KEY + "number"));
        numberBox.setMaxLength(HighwaySignText.MAX_LABEL_LENGTH);
        numberBox.setFilter(s -> s.chars().noneMatch(c -> c == '{' || c == '}' || c == '|'));
        numberBox.setValue(number);
        numberBox.setResponder(value -> number = value);
        numberBox.setHint(Component.translatable(KEY + "number").withStyle(style -> style.withColor(HINT_COLOR)));
        numberBox.setTooltip(Tooltip.create(Component.translatable(KEY + "number.tooltip")));
        addRenderableWidget(numberBox);

        cells.clear();
        categories.clear();
        int row = 0;
        for (Map.Entry<String, List<HighwaySymbol>> category : HighwaySymbols.getByCategory().entrySet()) {
            categories.add(new CategoryLabel(Component.translatable(HighwaySymbol.getCategoryTranslationKey(category.getKey())), row));
            for (int i = 0; i < category.getValue().size(); i++) {
                final HighwaySymbol symbol = category.getValue().get(i);
                Button button = addRenderableWidget(Button.builder(Component.empty(), b -> insert(symbol))
                    .bounds(left + CATEGORY_WIDTH + (i % COLUMNS) * CELL_STEP_X, 0, CELL_WIDTH, CELL_HEIGHT)
                    .tooltip(Tooltip.create(Component.translatable(symbol.getTranslationKey()))).build());
                cells.add(new Cell(symbol, button, row + i / COLUMNS));
            }
            row += (category.getValue().size() + COLUMNS - 1) / COLUMNS;
        }
        rowCount = row;
        visibleRows = Math.max(1, (height - 28 - GRID_TOP) / CELL_STEP_Y);
        // Right of the grid, partly in the margin of the screen.
        scrollBar = new ScrollBar(left + CONTENT_WIDTH - 2, GRID_TOP, visibleRows * CELL_STEP_Y - (CELL_STEP_Y - CELL_HEIGHT), rowCount, visibleRows, this::scrollTo);
        scrollTo(scrollRow);

        final int buttonWidth = CONTENT_WIDTH / 2 - 2;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> done()).bounds(left, height - 24, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(left + CONTENT_WIDTH - buttonWidth, height - 24, buttonWidth, 20).build());
    }

    private void scrollTo(int row) {
        scrollRow = Math.max(0, Math.min(row, rowCount - visibleRows));
        for (Cell cell : cells) {
            cell.button().setY(rowY(cell.row()));
            cell.button().visible = isRowVisible(cell.row());
        }
    }

    private int rowY(int row) {
        return GRID_TOP + (row - scrollRow) * CELL_STEP_Y;
    }

    private boolean isRowVisible(int row) {
        return row >= scrollRow && row < scrollRow + visibleRows;
    }

    /** @return The label for a new symbol: the entered number, with the prefix of the symbol if it only starts with a digit. */
    private String labelFor(HighwaySymbol symbol) {
        if (!symbol.hasLabel()) {
            return "";
        }
        String entered = number.trim();
        if (entered.isEmpty()) {
            return symbol.label().example();
        }
        String full = Character.isDigit(entered.charAt(0)) ? symbol.label().prefix() + entered : entered;
        return full.substring(0, Math.min(full.length(), HighwaySignText.MAX_LABEL_LENGTH));
    }

    /** Replaces the selection of the text box with a symbol, or inserts it at the cursor. */
    private void insert(HighwaySymbol symbol) {
        String inserted = HighwaySignText.format(symbol, labelFor(symbol));
        // The text box would cut off the symbol if it does not fit.
        if (textBox.getValue().length() - textBox.getHighlighted().length() + inserted.length() > HighwaySignLine.MAX_TEXT_LENGTH) {
            lineFull = true;
            return;
        }
        textBox.insertText(inserted);
    }

    private void done() {
        line.setText(textBox.getValue());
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
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && getFocused() instanceof EditBox) {
            done();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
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
        if (mouseY >= GRID_TOP && scrollBar.isVisible()) {
            scrollTo(scrollRow - (int)Math.signum(scrollY));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Draws the background (see below) and all widgets.
        super.render(graphics, mouseX, mouseY, partialTick);

        for (Cell cell : cells) {
            if (cell.button().visible) {
                renderSymbol(graphics, cell.symbol(), cell.button().getX(), cell.button().getY());
            }
        }
    }

    /** Draws everything behind the widgets. {@link Screen#render} calls this before it draws the widgets. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        if (lineFull) {
            graphics.drawCenteredString(font, Component.translatable(KEY + "line_full"), width / 2, 4, ERROR_COLOR);
        } else {
            graphics.drawCenteredString(font, title, width / 2, 4, TEXT_COLOR);
        }
        HighwaySignPreview.draw(graphics, font, preview, (width - PREVIEW_BLOCKS * PREVIEW_HEIGHT) / 2, PREVIEW_TOP, PREVIEW_HEIGHT);

        for (CategoryLabel category : categories) {
            if (isRowVisible(category.row())) {
                graphics.drawString(font, category.text(), left(), rowY(category.row()) + 6, TEXT_COLOR);
            }
        }
        if (scrollBar.isVisible()) {
            Component scroll = Component.literal((scrollRow + 1) + "-" + (scrollRow + visibleRows) + " / " + rowCount);
            graphics.drawString(font, scroll, left() + CONTENT_WIDTH - font.width(scroll), 4, HINT_COLOR);
        }
        scrollBar.render(graphics, scrollRow);
    }

    /** Draws a symbol centered in its cell, scaled down if it is too large. */
    private void renderSymbol(GuiGraphics graphics, HighwaySymbol symbol, int x, int y) {
        final String label = labelFor(symbol);
        final float symbolWidth = symbol.getWidth(label, preview.getFont(), font.getSplitter()::stringWidth);
        final float scale = Math.min(1.0f, Math.min((CELL_WIDTH - 2) / symbolWidth, (CELL_HEIGHT - 4) / symbol.height()));
        SymbolRun run = SymbolRun.create(symbol, label, x + (CELL_WIDTH - symbolWidth * scale) / 2.0f, y + CELL_HEIGHT / 2.0f, scale,
            preview.getFont(), font.getSplitter()::stringWidth);
        HighwaySymbolRenderer.drawInGui(graphics, font, run, TEXT_COLOR);
    }
}
