package dev.remake1.tchighwaysigns.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import org.lwjgl.glfw.GLFW;

import dev.architectury.networking.NetworkManager;
import dev.remake1.tchighwaysigns.block.HighwaySignBlock.ResizeResult;
import dev.remake1.tchighwaysigns.block.entity.HighwaySignBlockEntity;
import dev.remake1.tchighwaysigns.client.HighwaySignClipboard;
import dev.remake1.tchighwaysigns.client.screen.EditorButton.Role;
import dev.remake1.tchighwaysigns.data.HighlightArea;
import dev.remake1.tchighwaysigns.data.HighwayArrow;
import dev.remake1.tchighwaysigns.data.HighwaySignColorPresets;
import dev.remake1.tchighwaysigns.data.HighwaySignData;
import dev.remake1.tchighwaysigns.data.HighwaySignFont;
import dev.remake1.tchighwaysigns.data.HighwaySignLine;
import dev.remake1.tchighwaysigns.data.HighwaySignLine.ArrowSide;
import dev.remake1.tchighwaysigns.data.TextAlignment;
import dev.remake1.tchighwaysigns.network.packets.cts.HighwaySignPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

/**
 * Editor for highway signs. Opened by right-clicking a highway sign with a wrench.
 * All changes are made on a local copy and only sent to the server when "Done" is pressed.
 * <p>
 * The settings are split into two tabs: the text lines with a toolbar for the selected line, and everything that
 * belongs to the whole sign.
 * </p>
 */
public class HighwaySignEditorScreen extends Screen {

    private static final String KEY = "gui.tchighwaysigns.highway_sign.";

    // The smallest possible screen is 320 x 240.
    private static final int MIN_CONTENT_WIDTH = 304;
    private static final int MAX_CONTENT_WIDTH = 344;
    private static final int TITLE_Y = 4;
    private static final int PREVIEW_TOP = 15;
    private static final int MIN_PREVIEW_HEIGHT = 48;
    private static final int MAX_PREVIEW_HEIGHT = 90;
    private static final float MAX_PREVIEW_SCALE = 48.0f;
    private static final int TAB_WIDTH = 84;
    private static final int TAB_HEIGHT = 16;
    private static final int BOTTOM_BUTTON_HEIGHT = 20;

    private static final int WIDGET_SIZE = 16;
    private static final int ROW_STEP = WIDGET_SIZE + 2;
    private static final int PANEL_PADDING = 4;
    private static final int PANEL_GAP = 3;
    private static final int PANEL_TITLE_HEIGHT = 11;
    private static final int STEPPER_VALUE_WIDTH = 34;
    private static final int LINE_HEADER_HEIGHT = 15;
    private static final int LINE_PANEL_HEIGHT = PANEL_PADDING * 2 + LINE_HEADER_HEIGHT + PANEL_TITLE_HEIGHT + WIDGET_SIZE;
    private static final int LINE_NUMBER_WIDTH = 16;
    private static final int SCROLLBAR_WIDTH = 3;

    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int HINT_COLOR = 0xFFA0A0A0;
    private static final int GROUP_COLOR = 0xFFFFD37F;
    private static final int STATUS_COLOR = 0xFFFF5555;
    private static final int PANEL_COLOR = 0xA0101010;
    private static final int PANEL_BORDER_COLOR = 0xFF505050;
    private static final int SELECTED_ROW_COLOR = 0x50FFFFFF;
    private static final int SERVER_TIMEOUT_TICKS = 200;
    /** How long messages that are no errors replace the title. */
    private static final int STATUS_TICKS = 100;
    private static final float[] SCALES = { 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f };

    private enum Tab { TEXT, SIGN }

    private static record Label(Component text, int x, int y, int color) {}
    private static record Panel(int x, int y, int width, int height) {}
    private static record LineBox(EditBox box, int index) {}

    private final BlockPos anchor;
    private final HighwaySignData data;

    private final List<Panel> panels = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private final List<LineBox> lineBoxes = new ArrayList<>();
    /** The toolbar of the selected line. Replaced on its own if another line is selected, so that the text box keeps the focus. */
    private final List<AbstractWidget> lineWidgets = new ArrayList<>();
    private final List<Label> lineLabels = new ArrayList<>();

    private Tab tab = Tab.TEXT;
    private int selectedLine = 0;
    private int scrollOffset = 0;
    private int visibleLines = 1;
    private boolean draggingScrollbar = false;
    private boolean needsRebuild = false;
    private boolean needsLineRebuild = false;
    private boolean focusSelectedLine = false;
    private boolean waitingForServer = false;
    private int waitTicks = 0;
    private Component status = null;
    private boolean statusIsError = false;
    private int statusTicks = 0;

    public HighwaySignEditorScreen(HighwaySignBlockEntity blockEntity) {
        super(Component.translatable(KEY + "title"));
        this.anchor = blockEntity.getBlockPos();
        this.data = blockEntity.getData().copy();
        if (data.getLines().isEmpty()) {
            data.getLines().add(new HighwaySignLine());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // --- Layout ---

    private int contentWidth() {
        return Mth.clamp(width - 16, MIN_CONTENT_WIDTH, MAX_CONTENT_WIDTH);
    }

    private int left() {
        return (width - contentWidth()) / 2;
    }

    private int previewHeight() {
        return Mth.clamp(height / 5, MIN_PREVIEW_HEIGHT, MAX_PREVIEW_HEIGHT);
    }

    private int tabsTop() {
        return PREVIEW_TOP + previewHeight() + 4;
    }

    private int contentTop() {
        return tabsTop() + TAB_HEIGHT + 2;
    }

    private int bottomBarTop() {
        return height - BOTTOM_BUTTON_HEIGHT - 3;
    }

    private int linesTop() {
        return contentTop() + LINE_PANEL_HEIGHT + PANEL_GAP + 3;
    }

    private int maxScrollOffset() {
        return Math.max(0, data.getLines().size() - visibleLines);
    }

    private void requestRebuild() {
        needsRebuild = true;
    }

    @Override
    protected void init() {
        panels.clear();
        labels.clear();
        lineBoxes.clear();
        lineWidgets.clear();
        lineLabels.clear();

        final int left = left();
        final int right = left + contentWidth();
        addTab(left, Tab.TEXT);
        addTab(left + TAB_WIDTH + 2, Tab.SIGN);
        addBottomBar(left, right, bottomBarTop());

        if (tab == Tab.TEXT) {
            initTextTab(left, right);
        } else {
            initSignTab(left, right);
        }
    }

    private void addTab(int x, Tab value) {
        final String key = KEY + "tab." + value.name().toLowerCase(Locale.ROOT);
        addRenderableWidget(new EditorButton(x, tabsTop(), TAB_WIDTH, TAB_HEIGHT, Role.SETTING, Component.translatable(key), () -> {
            tab = value;
            requestRebuild();
        }).selected(tab == value).tip(Component.translatable(key + ".tooltip")));
    }

    /** Tools for the whole sign on the left, leaving the editor on the right. */
    private void addBottomBar(int left, int right, int y) {
        final int iconWidth = 24;
        final int leaveWidth = 40;
        final Component templates = Component.translatable(KEY + "templates");
        final int templatesWidth = font.width(templates) + EditorIcon.SIZE + 16;

        int x = left;
        addRenderableWidget(new EditorButton(x, y, templatesWidth, BOTTOM_BUTTON_HEIGHT, Role.TOOL, templates, this::openTemplatePicker)
            .iconWithText(EditorIcon.TEMPLATES).tip(Component.translatable(KEY + "templates.tooltip")));
        x += templatesWidth + 8;
        addRenderableWidget(new EditorButton(x, y, iconWidth, BOTTOM_BUTTON_HEIGHT, Role.TOOL, Component.translatable(KEY + "copy"), this::copy)
            .icon(EditorIcon.COPY).tip(Component.translatable(KEY + "copy.tooltip")));
        x += iconWidth + 2;
        addRenderableWidget(new EditorButton(x, y, iconWidth, BOTTOM_BUTTON_HEIGHT, Role.TOOL, Component.translatable(KEY + "paste"), this::paste)
            .icon(EditorIcon.PASTE).tip(Component.translatable(KEY + "paste.tooltip")));

        addRenderableWidget(new EditorButton(right - leaveWidth * 2 - 2, y, leaveWidth, BOTTOM_BUTTON_HEIGHT, Role.DANGER, CommonComponents.GUI_CANCEL, this::onClose)
            .icon(EditorIcon.CANCEL).tip(Component.translatable(KEY + "cancel.tooltip")));
        addRenderableWidget(new EditorButton(right - leaveWidth, y, leaveWidth, BOTTOM_BUTTON_HEIGHT, Role.CONFIRM, CommonComponents.GUI_DONE, this::save)
            .icon(EditorIcon.DONE).enabled(!waitingForServer).tip(Component.translatable(KEY + "done.tooltip")));
    }

    /** Adds the frame of a group of settings. */
    private void addPanel(int x, int y, int width, int height, String titleKey) {
        panels.add(new Panel(x, y, width, height));
        labels.add(new Label(Component.translatable(KEY + titleKey), x + PANEL_PADDING, y + PANEL_PADDING, GROUP_COLOR));
    }

    /**
     * Adds a value with a button to decrease and one to increase it.
     * @return The x coordinate behind the added widgets.
     */
    private int addStepper(Consumer<AbstractWidget> widgets, List<Label> labels, int x, int y, int valueWidth, String value, Component name,
        boolean canDecrease, boolean canIncrease, Runnable decrease, Runnable increase) {
        widgets.accept(new EditorButton(x, y, WIDGET_SIZE, WIDGET_SIZE, Role.SETTING, Component.translatable(KEY + "decrease", name), decrease)
            .icon(EditorIcon.MINUS).enabled(canDecrease).tip(Component.translatable(KEY + "decrease", name)));
        x += WIDGET_SIZE;
        labels.add(new Label(Component.literal(value), x + (valueWidth - font.width(value) + 1) / 2, y + 4, TEXT_COLOR));
        x += valueWidth;
        widgets.accept(new EditorButton(x, y, WIDGET_SIZE, WIDGET_SIZE, Role.SETTING, Component.translatable(KEY + "increase", name), increase)
            .icon(EditorIcon.PLUS).enabled(canIncrease).tip(Component.translatable(KEY + "increase", name)));
        return x + WIDGET_SIZE;
    }

    private int addScaleStepper(Consumer<AbstractWidget> widgets, List<Label> labels, int x, int y, float value, Component name, boolean enabled, Consumer<Float> setter) {
        return addStepper(widgets, labels, x, y, STEPPER_VALUE_WIDTH, String.format(Locale.ROOT, "%.2fx", value), name,
            enabled && value > SCALES[0], enabled && value < SCALES[SCALES.length - 1],
            () -> {
                setter.accept(nextScale(value, -1));
                requestRebuild();
            }, () -> {
                setter.accept(nextScale(value, 1));
                requestRebuild();
            });
    }

    // --- Tab: settings of the whole sign ---

    private void initSignTab(int left, int right) {
        final int rowPanelHeight = PANEL_PADDING * 2 + PANEL_TITLE_HEIGHT + WIDGET_SIZE;
        int y = contentTop();

        // Size and style share a row.
        final int sizeWidth = 178;
        addPanel(left, y, sizeWidth, rowPanelHeight, "size");
        final int rowY = y + PANEL_PADDING + PANEL_TITLE_HEIGHT;
        int x = addSizeSetting(left + PANEL_PADDING, rowY, "width", data.getWidth(), HighwaySignData.MIN_WIDTH, HighwaySignData.MAX_WIDTH, w -> data.setSize(w, data.getHeight()));
        addSizeSetting(x + 8, rowY, "height", data.getHeight(), HighwaySignData.MIN_HEIGHT, HighwaySignData.MAX_HEIGHT, h -> data.setSize(data.getWidth(), h));

        final int styleX = left + sizeWidth + PANEL_GAP;
        addPanel(styleX, y, right - styleX, rowPanelHeight, "style");
        final int fontWidth = 28;
        addRenderableWidget(new EditorButton(styleX + PANEL_PADDING, rowY, fontWidth, WIDGET_SIZE, Role.SETTING, data.getFont().format("Aa"), () -> {
            data.setFont(cycle(HighwaySignFont.values(), data.getFont()));
            requestRebuild();
        }).tip(Component.translatable(KEY + "font", data.getFont().getValueTranslation())));
        final int borderX = styleX + PANEL_PADDING + fontWidth + 2;
        final int cornersX = right - PANEL_PADDING - WIDGET_SIZE;
        addRenderableWidget(new EditorButton(borderX, rowY, cornersX - 2 - borderX, WIDGET_SIZE, Role.SETTING,
            Component.translatable(KEY + "border").append(": ").append(CommonComponents.optionStatus(data.hasBorder())), () -> {
                data.setBorder(!data.hasBorder());
                requestRebuild();
            }));
        final Component corners = CommonComponents.optionStatus(Component.translatable(KEY + "rounded_corners"), data.hasRoundedCorners());
        addRenderableWidget(new EditorButton(cornersX, rowY, WIDGET_SIZE, WIDGET_SIZE, Role.SETTING, corners, () -> {
            data.setRoundedCorners(!data.hasRoundedCorners());
            requestRebuild();
        }).icon(EditorIcon.ROUNDED_CORNERS).selected(data.hasRoundedCorners()).tip(corners));
        y += rowPanelHeight + PANEL_GAP;

        final int colorsHeight = rowPanelHeight + ROW_STEP;
        addPanel(left, y, right - left, colorsHeight, "colors");
        final Component background = Component.translatable(KEY + "background");
        final Component text = Component.translatable(KEY + "text_color");
        final int swatchesX = left + PANEL_PADDING + Math.max(font.width(background), font.width(text)) + 8;
        addColorRow(left + PANEL_PADDING, swatchesX, y + PANEL_PADDING + PANEL_TITLE_HEIGHT, background, data.getBackgroundColor(), data::setBackgroundColor);
        addColorRow(left + PANEL_PADDING, swatchesX, y + PANEL_PADDING + PANEL_TITLE_HEIGHT + ROW_STEP, text, data.getTextColor(), data::setTextColor);
        y += colorsHeight + PANEL_GAP;

        addPanel(left, y, right - left, rowPanelHeight, "lanes");
        addLaneRow(left + PANEL_PADDING, right - PANEL_PADDING, y + PANEL_PADDING + PANEL_TITLE_HEIGHT);
    }

    private int addSizeSetting(int x, int y, String nameKey, int value, int min, int max, IntConsumer setter) {
        final Component name = Component.translatable(KEY + nameKey);
        labels.add(new Label(name, x, y + 4, TEXT_COLOR));
        return addStepper(this::addRenderableWidget, labels, x + font.width(name) + 4, y, 14, Integer.toString(value), name, value > min, value < max, () -> {
            setter.accept(value - 1);
            requestRebuild();
        }, () -> {
            setter.accept(value + 1);
            requestRebuild();
        });
    }

    private void addColorRow(int labelX, int x, int y, Component label, int current, IntConsumer setter) {
        labels.add(new Label(label, labelX, y + 4, TEXT_COLOR));
        boolean custom = true;
        for (int color : HighwaySignColorPresets.ALL) {
            final boolean selected = (current | 0xFF000000) == color;
            custom &= !selected;
            addRenderableWidget(new EditorButton(x, y, WIDGET_SIZE, WIDGET_SIZE, Role.SETTING, label.copy().append(": " + hex(color)), () -> {
                setter.accept(color);
                requestRebuild();
            }).face((graphics, button, c) -> drawSwatch(graphics, button, color)).selected(selected));
            x += ROW_STEP;
        }

        // Shows all hues, or the picked color if it is not one of the presets.
        final Component tooltip = Component.translatable(KEY + "custom_color", hex(current));
        EditorButton picker = new EditorButton(x + 4, y, WIDGET_SIZE * 2, WIDGET_SIZE, Role.SETTING, tooltip, () -> openColorPicker(current, setter, null));
        if (custom) {
            picker.face((graphics, button, c) -> drawSwatch(graphics, button, current));
        } else {
            picker.face((graphics, button, c) -> drawHues(graphics, button));
        }
        addRenderableWidget(picker.selected(custom).tip(tooltip));
    }

    private void addLaneRow(int left, int right, int y) {
        final List<HighwayArrow> lanes = data.getLaneArrows();
        final int count = lanes.size();
        int x = addStepper(this::addRenderableWidget, labels, left, y, 14, Integer.toString(count), Component.translatable(KEY + "lanes"),
            count > 0, count < HighwaySignData.MAX_LANES, () -> {
                resizeLanes(count - 1);
                requestRebuild();
            }, () -> {
                resizeLanes(count + 1);
                requestRebuild();
            }) + 6;
        if (lanes.isEmpty()) {
            labels.add(new Label(Component.translatable(KEY + "lanes.none"), x, y + 4, HINT_COLOR));
            return;
        }

        final int scaleX = right - WIDGET_SIZE * 2 - STEPPER_VALUE_WIDTH;
        addScaleStepper(this::addRenderableWidget, labels, scaleX, y, data.getLaneArrowScale(), Component.translatable(KEY + "lanes.scale"), true, data::setLaneArrowScale);

        // The lane buttons share the space between the two steppers.
        final int step = Math.min(24, (scaleX - 4 - x) / count);
        for (int i = 0; i < count; i++) {
            final int index = i;
            final HighwayArrow arrow = lanes.get(i);
            final Component tooltip = Component.translatable(KEY + "lanes.arrow", index + 1, arrow.getValueTranslation());
            addRenderableWidget(new EditorButton(x, y, step - 2, WIDGET_SIZE, Role.SETTING, tooltip, () -> {
                lanes.set(index, cycle(HighwayArrow.values(), arrow));
                requestRebuild();
            }).face((graphics, button, color) -> drawArrowFace(graphics, button, arrow, color)).tip(tooltip));
            x += step;
        }
    }

    /** Adds lanes (copying the arrow of the last lane) or removes lanes from the right. */
    private void resizeLanes(int count) {
        final List<HighwayArrow> lanes = data.getLaneArrows();
        count = Math.max(0, Math.min(HighwaySignData.MAX_LANES, count));
        while (lanes.size() < count) {
            lanes.add(lanes.isEmpty() ? HighwayArrow.DOWN : lanes.get(lanes.size() - 1));
        }
        while (lanes.size() > count) {
            lanes.remove(lanes.size() - 1);
        }
    }

    // --- Tab: text lines ---

    private void initTextTab(int left, int right) {
        final int lineCount = data.getLines().size();
        final Component addText = Component.translatable(KEY + "add_line", lineCount, data.getMaxLines());
        final int addWidth = font.width(addText) + 12;
        addRenderableWidget(new EditorButton(right - addWidth, tabsTop(), addWidth, TAB_HEIGHT, Role.CONFIRM, addText, () -> {
            data.getLines().add(new HighwaySignLine());
            selectLine(data.getLines().size() - 1);
        }).enabled(data.canAddLine()));

        panels.add(new Panel(left, contentTop(), right - left, LINE_PANEL_HEIGHT));

        visibleLines = Math.max(1, (bottomBarTop() - 4 - linesTop()) / ROW_STEP);
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScrollOffset());
        final int shownLines = Math.min(lineCount, visibleLines);
        if (shownLines > 0) {
            panels.add(new Panel(left, linesTop() - 3, right - left, shownLines * ROW_STEP + 4));
        }
        for (int i = scrollOffset; i < scrollOffset + shownLines; i++) {
            addLineBox(left, right, linesTop() + (i - scrollOffset) * ROW_STEP, i);
        }

        rebuildLineToolbar();
    }

    private void addLineBox(int left, int right, int y, int index) {
        final HighwaySignLine line = data.getLines().get(index);
        final int x = left + LINE_NUMBER_WIDTH;
        EditBox box = new EditBox(font, x + 1, y + 1, right - SCROLLBAR_WIDTH - 5 - x, WIDGET_SIZE - 2, Component.translatable(KEY + "line.text"));
        box.setMaxLength(HighwaySignLine.MAX_TEXT_LENGTH);
        box.setValue(line.getText());
        box.setResponder(line::setText);
        addRenderableWidget(box);
        lineBoxes.add(new LineBox(box, index));
    }

    /** Selects a line, scrolls to it and focuses its text box. */
    private void selectLine(int index) {
        selectedLine = index;
        scrollOffset = Mth.clamp(scrollOffset, index - visibleLines + 1, index);
        focusSelectedLine = true;
        requestRebuild();
    }

    private void moveSelectedLine(int direction) {
        final List<HighwaySignLine> lines = data.getLines();
        final int target = selectedLine + direction;
        HighwaySignLine line = lines.get(selectedLine);
        lines.set(selectedLine, lines.get(target));
        lines.set(target, line);
        selectLine(target);
    }

    private <T extends AbstractWidget> T addLineWidget(T widget) {
        lineWidgets.add(widget);
        return addRenderableWidget(widget);
    }

    /** Creates the settings of the selected line, separated into groups. */
    private void rebuildLineToolbar() {
        lineWidgets.forEach(this::removeWidget);
        lineWidgets.clear();
        lineLabels.clear();

        final int left = left() + PANEL_PADDING;
        final int right = left() + contentWidth() - PANEL_PADDING;
        final int lineCount = data.getLines().size();
        int y = contentTop() + PANEL_PADDING;
        if (lineCount == 0) {
            lineLabels.add(new Label(Component.translatable(KEY + "line.none"), left, y + 3, HINT_COLOR));
            return;
        }
        selectedLine = Mth.clamp(selectedLine, 0, lineCount - 1);
        final int index = selectedLine;
        final HighwaySignLine line = data.getLines().get(index);

        // --- Header: actions ---
        final int buttonHeight = LINE_HEADER_HEIGHT - 1;
        lineLabels.add(new Label(Component.translatable(KEY + "line.selected", index + 1), left, y + 3, TEXT_COLOR));
        int x = right - 20;
        addLineWidget(new EditorButton(x, y, 20, buttonHeight, Role.DANGER, Component.translatable(KEY + "line.remove"), () -> {
            data.getLines().remove(index);
            requestRebuild();
        }).icon(EditorIcon.REMOVE).tip(Component.translatable(KEY + "line.remove")));
        x -= 28;
        addLineWidget(new EditorButton(x, y, 20, buttonHeight, Role.SETTING, Component.translatable(KEY + "line.move_down"), () -> moveSelectedLine(1))
            .icon(EditorIcon.DOWN).enabled(index < lineCount - 1).tip(Component.translatable(KEY + "line.move_down")));
        x -= 21;
        addLineWidget(new EditorButton(x, y, 20, buttonHeight, Role.SETTING, Component.translatable(KEY + "line.move_up"), () -> moveSelectedLine(-1))
            .icon(EditorIcon.UP).enabled(index > 0).tip(Component.translatable(KEY + "line.move_up")));
        final Component symbols = Component.translatable(KEY + "line.symbols.button");
        final int symbolsWidth = font.width(symbols) + EditorIcon.SIZE + 14;
        x -= symbolsWidth + 8;
        addLineWidget(new EditorButton(x, y, symbolsWidth, buttonHeight, Role.TOOL, symbols, () -> openSymbolPicker(line))
            .iconWithText(EditorIcon.SYMBOLS).tip(Component.translatable(KEY + "line.symbols")));
        y += LINE_HEADER_HEIGHT;

        // --- Settings ---
        final int scaleWidth = WIDGET_SIZE * 2 + STEPPER_VALUE_WIDTH;
        final int positionWidth = ROW_STEP * 4 + 4;
        final int colorsWidth = ROW_STEP * 2;
        final int arrowWidth = ROW_STEP * 2 + 4;
        final int gap = (right - left - scaleWidth - positionWidth - colorsWidth - arrowWidth) / 3;
        final int captionY = y + 2;
        y += PANEL_TITLE_HEIGHT;

        x = left;
        lineLabels.add(new Label(Component.translatable(KEY + "line.scale"), x, captionY, GROUP_COLOR));
        addScaleStepper(this::addLineWidget, lineLabels, x, y, line.getScale(), Component.translatable(KEY + "line.scale"), true, line::setScale);
        x += scaleWidth + gap;

        lineLabels.add(new Label(Component.translatable(KEY + "line.group.position"), x, captionY, GROUP_COLOR));
        addAlignmentButton(x, y, line, TextAlignment.LEFT, EditorIcon.ALIGN_LEFT);
        addAlignmentButton(x + ROW_STEP, y, line, TextAlignment.CENTER, EditorIcon.ALIGN_CENTER);
        addAlignmentButton(x + ROW_STEP * 2, y, line, TextAlignment.RIGHT, EditorIcon.ALIGN_RIGHT);
        final Component position = Component.translatable(KEY + "line.position", Component.translatable(KEY + "line.position." + (line.sticksToBottom() ? "bottom" : "centered")));
        addLineWidget(new EditorButton(x + ROW_STEP * 3 + 4, y, WIDGET_SIZE, WIDGET_SIZE, Role.SETTING, position, () -> {
            line.setStickToBottom(!line.sticksToBottom());
            requestRebuild();
        }).icon(EditorIcon.STICK_TO_BOTTOM).selected(line.sticksToBottom()).tip(position));
        x += positionWidth + gap;

        lineLabels.add(new Label(Component.translatable(KEY + "line.group.colors"), x, captionY, GROUP_COLOR));
        addLineColorButton(x, y, "line.text_color", line.getCustomTextColor(), data.getTextColor(), line::setTextColor, null, () -> arrowColorOption(line),
            (graphics, button, color) -> {
                if (line.hasCustomTextColor()) {
                    graphics.fill(button.iconX() + 1, button.iconY() + 9, button.iconX() + EditorIcon.SIZE - 1, button.iconY() + EditorIcon.SIZE - 1, line.getCustomTextColor());
                }
                EditorIcon.TEXT_COLOR.draw(graphics, button.iconX(), button.iconY(), color);
            });
        addLineColorButton(x + ROW_STEP, y, "line.highlight", line.getHighlightColor(), HighwaySignColorPresets.WHITE, line::setHighlightColor,
            line.getHighlightArea().getValueTranslation(), () -> highlightAreaOption(line), (graphics, button, color) -> {
                if (line.hasHighlight()) {
                    graphics.fill(button.iconX(), button.iconY(), button.iconX() + EditorIcon.SIZE, button.iconY() + EditorIcon.SIZE, line.getHighlightColor());
                }
                EditorIcon.HIGHLIGHT.draw(graphics, button.iconX(), button.iconY(), line.hasHighlight() && isBright(line.getHighlightColor()) ? 0 : color);
            });
        x += colorsWidth + gap;

        lineLabels.add(new Label(Component.translatable(KEY + "line.group.arrow"), x, captionY, GROUP_COLOR));
        final Component arrow = Component.translatable(KEY + "line.arrow", line.getArrow().getValueTranslation());
        addLineWidget(new EditorButton(x, y, WIDGET_SIZE + 2, WIDGET_SIZE, Role.SETTING, arrow, () -> {
            line.setArrow(cycle(HighwayArrow.values(), line.getArrow()));
            requestRebuild();
        }).face((graphics, button, color) -> drawArrowFace(graphics, button, line.getArrow(), color)).tip(arrow));
        final Component side = Component.translatable(KEY + "line.arrow_side", Component.translatable(KEY + "arrow_side." + line.getArrowSide().getName()));
        addLineWidget(new EditorButton(x + WIDGET_SIZE + 4, y, WIDGET_SIZE + 4, WIDGET_SIZE, Role.SETTING, side, () -> {
            line.setArrowSide(cycle(ArrowSide.values(), line.getArrowSide()));
            requestRebuild();
        }).icon(arrowSideIcon(line.getArrowSide())).enabled(line.getArrow().isVisible()).tip(side));
    }

    private void addAlignmentButton(int x, int y, HighwaySignLine line, TextAlignment alignment, EditorIcon icon) {
        final Component tooltip = Component.translatable(KEY + "line.alignment", alignment.getValueTranslation());
        addLineWidget(new EditorButton(x, y, WIDGET_SIZE, WIDGET_SIZE, Role.SETTING, tooltip, () -> {
            line.setAlignment(alignment);
            requestRebuild();
        }).icon(icon).selected(line.getAlignment() == alignment).tip(tooltip));
    }

    /**
     * A button to pick an optional color of a line. Click opens the color picker, shift-click resets the color.
     * @param current The current color or {@link HighwaySignLine#NO_COLOR}.
     * @param initial The color the picker starts with if no color is set.
     * @param details Shown after the color in the tooltip if a color is set. Can be {@code null}.
     * @param option Creates the additional setting shown in the color picker.
     */
    private void addLineColorButton(int x, int y, String tooltipKey, int current, int initial, IntConsumer setter,
        Component details, Supplier<ColorPickerScreen.Option<?>> option, EditorButton.Face face) {
        final boolean isSet = current != HighwaySignLine.NO_COLOR;
        MutableComponent colorName = isSet ? Component.literal(hex(current)) : Component.translatable(KEY + tooltipKey + ".none");
        if (isSet && details != null) {
            colorName.append(", ").append(details);
        }
        final Component tooltip = Component.translatable(KEY + tooltipKey, colorName);
        addLineWidget(new EditorButton(x, y, WIDGET_SIZE, WIDGET_SIZE, Role.SETTING, tooltip, () -> {
            if (hasShiftDown()) {
                setter.accept(HighwaySignLine.NO_COLOR);
                requestRebuild();
                return;
            }
            openColorPicker(isSet ? current : initial, setter, option.get());
        }).face(face).tip(tooltip));
    }

    private static ColorPickerScreen.Option<Boolean> arrowColorOption(HighwaySignLine line) {
        return new ColorPickerScreen.Option<>(Component.translatable(KEY + "line.arrow_color"), List.of(true, false), line.arrowUsesLineColor(),
            useLineColor -> Component.translatable(KEY + "line.arrow_color." + (useLineColor ? "line" : "sign")), line::setArrowUsesLineColor);
    }

    private static ColorPickerScreen.Option<HighlightArea> highlightAreaOption(HighwaySignLine line) {
        return new ColorPickerScreen.Option<>(Component.translatable(KEY + "line.highlight_area"), List.of(HighlightArea.values()), line.getHighlightArea(),
            HighlightArea::getValueTranslation, line::setHighlightArea);
    }

    /**
     * Opens the color picker on top of this screen. The editor is shown again (and rebuilt) when the picker closes.
     * @param option An additional setting shown in the picker or {@code null}.
     */
    private void openColorPicker(int initialColor, IntConsumer setter, ColorPickerScreen.Option<?> option) {
        if (minecraft != null) {
            minecraft.setScreen(new ColorPickerScreen(this, initialColor, setter, option));
        }
    }

    /** Opens the symbol picker on top of this screen. The editor is shown again (and rebuilt) when the picker closes. */
    private void openSymbolPicker(HighwaySignLine line) {
        if (minecraft != null) {
            minecraft.setScreen(new SymbolPickerScreen(this, data, line));
        }
    }

    /** Opens the template picker on top of this screen. The editor is shown again (and rebuilt) when the picker closes. */
    private void openTemplatePicker() {
        if (minecraft != null) {
            minecraft.setScreen(new TemplatePickerScreen(this, template -> replaceContent(template, "template_applied")));
        }
    }

    private static float nextScale(float current, int direction) {
        int index = 2;
        for (int i = 0; i < SCALES.length; i++) {
            if (Math.abs(SCALES[i] - current) < 0.01f) {
                index = i;
                break;
            }
        }
        return SCALES[Math.floorMod(index + direction, SCALES.length)];
    }

    /** @return The next value, or the previous one while shift is held. */
    private static <T extends Enum<T>> T cycle(T[] values, T current) {
        return values[Math.floorMod(current.ordinal() + (hasShiftDown() ? -1 : 1), values.length)];
    }

    private static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    /** @return Whether black is easier to read on this color than white. */
    private static boolean isBright(int color) {
        return ((color >> 16) & 0xFF) * 0.3f + ((color >> 8) & 0xFF) * 0.59f + (color & 0xFF) * 0.11f > 140;
    }

    private static EditorIcon arrowSideIcon(ArrowSide side) {
        return switch (side) {
            case RIGHT -> EditorIcon.ARROW_RIGHT_EDGE;
            case LEFT_OF_TEXT -> EditorIcon.ARROW_LEFT_OF_TEXT;
            case RIGHT_OF_TEXT -> EditorIcon.ARROW_RIGHT_OF_TEXT;
            default -> EditorIcon.ARROW_LEFT_EDGE;
        };
    }

    // --- Button faces ---

    private static void drawSwatch(GuiGraphics graphics, EditorButton button, int color) {
        graphics.fill(button.getX() + 2, button.getY() + 2, button.getX() + button.getWidth() - 2, button.getY() + button.getHeight() - 2, color | 0xFF000000);
    }

    private static void drawHues(GuiGraphics graphics, EditorButton button) {
        final int hueWidth = button.getWidth() - 4;
        for (int i = 0; i < hueWidth; i++) {
            final int x = button.getX() + 2 + i;
            graphics.fill(x, button.getY() + 2, x + 1, button.getY() + button.getHeight() - 2, 0xFF000000 | Mth.hsvToRgb(i / (float)hueWidth, 0.8f, 1.0f));
        }
    }

    private static void drawArrowFace(GuiGraphics graphics, EditorButton button, HighwayArrow arrow, int color) {
        if (arrow.isVisible()) {
            HighwaySignPreview.drawArrow(graphics, button.iconX(), button.iconY(), 1.0f, arrow, 0, 0, EditorIcon.SIZE, color);
        } else {
            graphics.fill(button.iconX() + 3, button.iconY() + 5, button.iconX() + 9, button.iconY() + 6, color);
        }
    }

    // --- Actions ---

    /** Copies content and styles of the edited sign (including unsaved changes) to the clipboard. */
    private void copy() {
        HighwaySignClipboard.copy(data);
        setStatus(Component.translatable(KEY + "copied"), false);
    }

    /** Replaces everything in the editor with the copied sign. Applied to the world when "Done" is pressed. */
    private void paste() {
        HighwaySignClipboard.paste().ifPresentOrElse(pasted -> replaceContent(pasted, "pasted"),
            () -> setStatus(Component.translatable(KEY + "paste_invalid"), true));
    }

    /** @param statusKey Translation key of the message shown afterwards. */
    private void replaceContent(HighwaySignData content, String statusKey) {
        data.set(content);
        if (data.getLines().isEmpty()) {
            data.getLines().add(new HighwaySignLine());
        }
        scrollOffset = 0;
        selectedLine = 0;
        setStatus(Component.translatable(KEY + statusKey), false);
    }

    private void setStatus(Component text, boolean error) {
        status = text;
        statusIsError = error;
        statusTicks = 0;
        requestRebuild();
    }

    private void save() {
        if (waitingForServer) {
            return;
        }
        waitingForServer = true;
        waitTicks = 0;
        setStatus(Component.translatable(KEY + "saving"), false);
        NetworkManager.sendToServer(new HighwaySignPacket(anchor, data.copy()));
    }

    public BlockPos getAnchor() {
        return anchor;
    }

    /** Called on the client thread when the server answered the update request. */
    public void onServerResult(ResizeResult result) {
        if (!waitingForServer) {
            return;
        }
        waitingForServer = false;
        if (result == ResizeResult.OK) {
            onClose();
        } else {
            setStatus(Component.translatable(KEY + "error." + result.name().toLowerCase()), true);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (status != null && !statusIsError && !waitingForServer && ++statusTicks > STATUS_TICKS) {
            status = null;
        }
        if (waitingForServer && ++waitTicks > SERVER_TIMEOUT_TICKS) {
            waitingForServer = false;
            setStatus(Component.translatable(KEY + "error.timeout"), true);
        }
        if (minecraft != null && minecraft.level != null && !(minecraft.level.getBlockEntity(anchor) instanceof HighwaySignBlockEntity)) {
            onClose();
        }
    }

    // --- Input ---

    /** Selects the line whose text box was clicked or reached with the tab key. */
    @Override
    public void setFocused(GuiEventListener listener) {
        super.setFocused(listener);
        for (LineBox line : lineBoxes) {
            if (line.box() == listener && line.index() != selectedLine) {
                selectedLine = line.index();
                needsLineRebuild = true;
            }
        }
    }

    private int scrollbarX() {
        return left() + contentWidth() - SCROLLBAR_WIDTH - 2;
    }

    private boolean canScroll() {
        return tab == Tab.TEXT && maxScrollOffset() > 0;
    }

    private void scrollTo(int offset) {
        offset = Mth.clamp(offset, 0, maxScrollOffset());
        if (offset != scrollOffset) {
            scrollOffset = offset;
            requestRebuild();
        }
    }

    private void dragScrollbar(double mouseY) {
        final double position = (mouseY - linesTop()) / (visibleLines * ROW_STEP);
        scrollTo((int)Math.round(position * data.getLines().size() - visibleLines / 2.0));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && canScroll() && mouseX >= scrollbarX() - 1 && mouseX < left() + contentWidth()
            && mouseY >= linesTop() && mouseY < linesTop() + visibleLines * ROW_STEP) {
            draggingScrollbar = true;
            dragScrollbar(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScrollbar) {
            dragScrollbar(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScrollbar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (canScroll() && mouseY >= linesTop()) {
            scrollTo(scrollOffset - (int)Math.signum(scrollY));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // --- Rendering ---

    /** Widgets are only replaced here, never while they handle an input event. */
    private void applyPendingRebuild() {
        if (needsRebuild) {
            needsRebuild = false;
            needsLineRebuild = false;
            rebuildWidgets();
        } else if (needsLineRebuild) {
            needsLineRebuild = false;
            rebuildLineToolbar();
        }
        if (focusSelectedLine) {
            focusSelectedLine = false;
            lineBoxes.stream().filter(x -> x.index() == selectedLine).findFirst().ifPresent(x -> setFocused(x.box()));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        applyPendingRebuild();

        // Draws the background (see below) and all widgets.
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** Draws everything behind the widgets. {@link Screen#render} calls this before it draws the widgets. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        // Messages replace the title, there is no other free space on small screens.
        graphics.drawCenteredString(font, status == null ? title : status, width / 2, TITLE_Y, status != null && statusIsError ? STATUS_COLOR : TEXT_COLOR);
        renderPreview(graphics);

        for (Panel panel : panels) {
            graphics.fill(panel.x(), panel.y(), panel.x() + panel.width(), panel.y() + panel.height(), PANEL_COLOR);
            graphics.renderOutline(panel.x(), panel.y(), panel.width(), panel.height(), PANEL_BORDER_COLOR);
        }
        if (tab == Tab.TEXT) {
            renderLineNumbers(graphics);
        }
        for (Label label : labels) {
            graphics.drawString(font, label.text(), label.x(), label.y(), label.color());
        }
        for (Label label : lineLabels) {
            graphics.drawString(font, label.text(), label.x(), label.y(), label.color());
        }
    }

    private void renderLineNumbers(GuiGraphics graphics) {
        for (LineBox line : lineBoxes) {
            final int y = line.box().getY() - 1;
            final boolean selected = line.index() == selectedLine;
            if (selected) {
                graphics.fill(left() + 1, y - 1, scrollbarX() - 1, y + WIDGET_SIZE + 1, SELECTED_ROW_COLOR);
            }
            final String number = Integer.toString(line.index() + 1);
            graphics.drawString(font, number, left() + (LINE_NUMBER_WIDTH - font.width(number) + 1) / 2, y + 4, selected ? TEXT_COLOR : HINT_COLOR);
        }

        if (canScroll()) {
            final int trackHeight = visibleLines * ROW_STEP - 2;
            final int count = data.getLines().size();
            final int barTop = linesTop() + trackHeight * scrollOffset / count;
            final int barBottom = linesTop() + trackHeight * (scrollOffset + visibleLines) / count;
            graphics.fill(scrollbarX(), linesTop(), scrollbarX() + SCROLLBAR_WIDTH, linesTop() + trackHeight, 0xFF202020);
            graphics.fill(scrollbarX(), barTop, scrollbarX() + SCROLLBAR_WIDTH, barBottom, draggingScrollbar ? TEXT_COLOR : HINT_COLOR);
        }
    }

    private void renderPreview(GuiGraphics graphics) {
        final int previewHeight = previewHeight();
        final float pixelsPerBlock = Math.min(MAX_PREVIEW_SCALE, Math.min((float)contentWidth() / data.getWidth(), (float)previewHeight / data.getHeight()));
        final int w = Math.round(data.getWidth() * pixelsPerBlock);
        final int h = Math.round(data.getHeight() * pixelsPerBlock);
        HighwaySignPreview.draw(graphics, font, data, (width - w) / 2, PREVIEW_TOP + (previewHeight - h) / 2, pixelsPerBlock);
    }
}
