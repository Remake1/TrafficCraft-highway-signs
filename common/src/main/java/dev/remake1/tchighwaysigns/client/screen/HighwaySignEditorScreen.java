package dev.remake1.tchighwaysigns.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import dev.remake1.tchighwaysigns.block.HighwaySignBlock.ResizeResult;
import dev.remake1.tchighwaysigns.block.entity.HighwaySignBlockEntity;
import dev.remake1.tchighwaysigns.client.HighwaySignClipboard;
import dev.remake1.tchighwaysigns.data.HighlightArea;
import dev.remake1.tchighwaysigns.data.HighwayArrow;
import dev.remake1.tchighwaysigns.data.HighwaySignColorPresets;
import dev.remake1.tchighwaysigns.data.HighwaySignData;
import dev.remake1.tchighwaysigns.data.HighwaySignFont;
import dev.remake1.tchighwaysigns.data.HighwaySignLine;
import dev.remake1.tchighwaysigns.data.HighwaySignLine.ArrowSide;
import dev.remake1.tchighwaysigns.data.TextAlignment;
import dev.remake1.tchighwaysigns.network.packets.cts.HighwaySignPacket;
import dev.remake1.tchighwaysigns.registry.ModNetworkManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Editor for highway signs. Opened by right-clicking a highway sign with a wrench.
 * All changes are made on a local copy and only sent to the server when "Done" is pressed.
 */
public class HighwaySignEditorScreen extends Screen {

    private static final String KEY = "gui.tchighwaysigns.highway_sign.";

    private static final int CONTENT_WIDTH = 300;
    private static final int PREVIEW_TOP = 18;
    private static final int PREVIEW_HEIGHT = 50;
    private static final int ROW_HEIGHT = 20;
    private static final int WIDGET_HEIGHT = 18;
    private static final int SWATCH_SIZE = 18;
    private static final int LABEL_WIDTH = 64;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int STATUS_COLOR = 0xFFFF5555;
    private static final int SERVER_TIMEOUT_TICKS = 200;
    private static final float[] SCALES = { 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f };

    private static record Swatch(int x, int y, int color, boolean selected) {}
    private static record Label(Component text, int x, int y) {}

    private final BlockPos anchor;
    private final HighwaySignData data;

    private final List<Swatch> swatches = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private int scrollOffset = 0;
    private int visibleLines = 1;
    private boolean needsRebuild = false;
    private boolean waitingForServer = false;
    private int waitTicks = 0;
    private Component status = null;
    private boolean statusIsError = false;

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

    private int left() {
        return (width - CONTENT_WIDTH) / 2;
    }

    private int linesTop() {
        return PREVIEW_TOP + PREVIEW_HEIGHT + 4 + ROW_HEIGHT * 4 + 2;
    }

    private void requestRebuild() {
        needsRebuild = true;
    }

    @Override
    protected void init() {
        swatches.clear();
        labels.clear();

        final int left = left();
        int y = PREVIEW_TOP + PREVIEW_HEIGHT + 4;

        addRenderableWidget(Button.builder(Component.translatable(KEY + "templates"), b -> openTemplatePicker())
            .bounds(left, 2, 66, 14).tooltip(Tooltip.create(Component.translatable(KEY + "templates.tooltip"))).build());

        // --- Row 1: size, font and border ---
        labels.add(new Label(Component.translatable(KEY + "size"), left, y + 5));
        addSizePicker(left + LABEL_WIDTH, y, "W", data.getWidth(), HighwaySignData.MIN_WIDTH, HighwaySignData.MAX_WIDTH, w -> data.setSize(w, data.getHeight()));
        addSizePicker(left + LABEL_WIDTH + 70, y, "H", data.getHeight(), HighwaySignData.MIN_HEIGHT, HighwaySignData.MAX_HEIGHT, h -> data.setSize(data.getWidth(), h));
        addRenderableWidget(Button.builder(data.getFont().format("Aa"), b -> {
            HighwaySignFont[] values = HighwaySignFont.values();
            int step = hasShiftDown() ? values.length - 1 : 1;
            data.setFont(values[(data.getFont().ordinal() + step) % values.length]);
            requestRebuild();
        }).bounds(left + CONTENT_WIDTH - 96, y, 24, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "font", data.getFont().getValueTranslation()))).build());
        addRenderableWidget(Button.builder(Component.translatable(KEY + "border").append(": ").append(CommonComponents.optionStatus(data.hasBorder())), b -> {
            data.setBorder(!data.hasBorder());
            requestRebuild();
        }).bounds(left + CONTENT_WIDTH - 70, y, 70, WIDGET_HEIGHT).build());
        y += ROW_HEIGHT;

        // --- Row 2 and 3: colors ---
        addColorRow(left, y, Component.translatable(KEY + "background"), data.getBackgroundColor(), data::setBackgroundColor);
        y += ROW_HEIGHT;
        addColorRow(left, y, Component.translatable(KEY + "text_color"), data.getTextColor(), data::setTextColor);
        y += ROW_HEIGHT;

        // --- Row 4: lane arrows ---
        addLaneRow(left, y);

        // --- Lines ---
        final int linesTop = linesTop();
        visibleLines = Math.max(1, (height - 28 - linesTop) / ROW_HEIGHT);
        scrollOffset = Math.max(0, Math.min(scrollOffset, data.getLines().size() - visibleLines));
        for (int i = scrollOffset; i < Math.min(data.getLines().size(), scrollOffset + visibleLines); i++) {
            addLineRow(left, linesTop + (i - scrollOffset) * ROW_HEIGHT, i);
        }

        // --- Bottom bar ---
        final int bottom = height - 24;
        Button addLine = addRenderableWidget(Button.builder(Component.translatable(KEY + "add_line", data.getLines().size(), data.getMaxLines()), b -> {
            data.getLines().add(new HighwaySignLine());
            scrollOffset = Math.max(0, data.getLines().size() - visibleLines);
            requestRebuild();
        }).bounds(left, bottom, 70, 20).build());
        addLine.active = data.canAddLine();

        addRenderableWidget(Button.builder(Component.translatable(KEY + "copy"), b -> copy())
            .bounds(left + 74, bottom, 50, 20).tooltip(Tooltip.create(Component.translatable(KEY + "copy.tooltip"))).build());
        addRenderableWidget(Button.builder(Component.translatable(KEY + "paste"), b -> paste())
            .bounds(left + 126, bottom, 50, 20).tooltip(Tooltip.create(Component.translatable(KEY + "paste.tooltip"))).build());

        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(left + CONTENT_WIDTH - 122, bottom, 60, 20).build());
        Button done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> save()).bounds(left + CONTENT_WIDTH - 60, bottom, 60, 20).build());
        done.active = !waitingForServer;
    }

    private void addSizePicker(int x, int y, String name, int value, int min, int max, IntConsumer setter) {
        labels.add(new Label(Component.literal(name + ": " + value), x + 20, y + 5));
        Button minus = addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            setter.accept(value - 1);
            requestRebuild();
        }).bounds(x, y, 18, WIDGET_HEIGHT).build());
        minus.active = value > min;
        Button plus = addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            setter.accept(value + 1);
            requestRebuild();
        }).bounds(x + 48, y, 18, WIDGET_HEIGHT).build());
        plus.active = value < max;
    }

    private void addLaneRow(int left, int y) {
        final List<HighwayArrow> lanes = data.getLaneArrows();
        labels.add(new Label(Component.translatable(KEY + "lanes"), left, y + 5));
        addSizePicker(left + LABEL_WIDTH, y, "#", lanes.size(), 0, HighwaySignData.MAX_LANES, this::resizeLanes);

        // Lane buttons share the space between the count picker and the scale button.
        int x = left + LABEL_WIDTH + 70;
        final int available = left + CONTENT_WIDTH - 36 - 2 - x;
        final int step = lanes.isEmpty() ? 24 : Math.min(24, available / lanes.size());
        for (int i = 0; i < lanes.size(); i++) {
            final int index = i;
            final HighwayArrow arrow = lanes.get(i);
            addRenderableWidget(Button.builder(Component.literal(arrowSymbol(arrow)), b -> {
                lanes.set(index, cycleArrow(arrow));
                requestRebuild();
            }).bounds(x, y, step - 2, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "lanes.arrow", index + 1, arrow.getValueTranslation()))).build());
            x += step;
        }

        Button scale = addRenderableWidget(Button.builder(Component.literal(String.format("%.2fx", data.getLaneArrowScale())), b -> {
            data.setLaneArrowScale(nextScale(data.getLaneArrowScale(), hasShiftDown() ? -1 : 1));
            requestRebuild();
        }).bounds(left + CONTENT_WIDTH - 36, y, 36, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "lanes.scale"))).build());
        scale.active = !lanes.isEmpty();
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

    /** @return The next arrow, or the previous one while shift is held. */
    private static HighwayArrow cycleArrow(HighwayArrow current) {
        HighwayArrow[] values = HighwayArrow.values();
        int step = hasShiftDown() ? values.length - 1 : 1;
        return values[(current.ordinal() + step) % values.length];
    }

    private void addColorRow(int left, int y, Component label, int current, IntConsumer setter) {
        labels.add(new Label(label, left, y + 5));
        int x = left + LABEL_WIDTH;
        for (int color : HighwaySignColorPresets.ALL) {
            final int c = color;
            addRenderableWidget(Button.builder(Component.empty(), b -> {
                setter.accept(c);
                requestRebuild();
            }).bounds(x, y, SWATCH_SIZE, WIDGET_HEIGHT).build());
            swatches.add(new Swatch(x, y, c, (current | 0xFF000000) == c));
            x += SWATCH_SIZE + 2;
        }

        boolean custom = true;
        for (int color : HighwaySignColorPresets.ALL) {
            if ((current | 0xFF000000) == color) custom = false;
        }
        Button customButton = addRenderableWidget(Button.builder(Component.literal("..."), b -> {
            openColorPicker(current, setter, null);
        }).bounds(x, y, SWATCH_SIZE + 12, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "custom_color", String.format("#%06X", current & 0xFFFFFF)))).build());
        if (custom) {
            swatches.add(new Swatch(x + SWATCH_SIZE + 14, y, current, true));
        }
    }

    private void addLineRow(int left, int y, int index) {
        final HighwaySignLine line = data.getLines().get(index);
        int x = left;

        EditBox text = new EditBox(font, x + 1, y + 1, 66, WIDGET_HEIGHT - 2, Component.translatable(KEY + "line.text"));
        text.setMaxLength(HighwaySignLine.MAX_TEXT_LENGTH);
        text.setValue(line.getText());
        text.setResponder(line::setText);
        addRenderableWidget(text);
        x += 70;

        addRenderableWidget(Button.builder(Component.literal("\u2606"), b -> openSymbolPicker(line))
            .bounds(x, y, 18, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "line.symbols"))).build());
        x += 20;

        addRenderableWidget(Button.builder(Component.literal(alignmentSymbol(line.getAlignment())), b -> {
            line.setAlignment(line.getAlignment().next());
            requestRebuild();
        }).bounds(x, y, 18, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "line.alignment", line.getAlignment().getValueTranslation()))).build());
        x += 20;

        addRenderableWidget(Button.builder(Component.literal(line.sticksToBottom() ? "\u2913" : "\u2195"), b -> {
            line.setStickToBottom(!line.sticksToBottom());
            requestRebuild();
        }).bounds(x, y, 18, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "line.position",
            Component.translatable(KEY + "line.position." + (line.sticksToBottom() ? "bottom" : "centered"))))).build());
        x += 20;

        addRenderableWidget(Button.builder(Component.literal(String.format("%.2fx", line.getScale())), b -> {
            line.setScale(nextScale(line.getScale(), hasShiftDown() ? -1 : 1));
            requestRebuild();
        }).bounds(x, y, 36, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "line.scale"))).build());
        x += 38;

        addLineColorButton(x, y, "A", "line.text_color", line.getCustomTextColor(), data.getTextColor(), line::setTextColor, null, () -> arrowColorOption(line));
        x += SWATCH_SIZE + 2;
        addLineColorButton(x, y, "\u25A2", "line.highlight", line.getHighlightColor(), HighwaySignColorPresets.WHITE, line::setHighlightColor,
            line.getHighlightArea().getValueTranslation(), () -> highlightAreaOption(line));
        x += SWATCH_SIZE + 2;

        addRenderableWidget(Button.builder(Component.literal(arrowSymbol(line.getArrow())), b -> {
            line.setArrow(cycleArrow(line.getArrow()));
            requestRebuild();
        }).bounds(x, y, 20, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "line.arrow", line.getArrow().getValueTranslation()))).build());
        x += 22;

        Button side = addRenderableWidget(Button.builder(Component.literal(arrowSideSymbol(line.getArrowSide())), b -> {
            ArrowSide[] values = ArrowSide.values();
            int step = hasShiftDown() ? values.length - 1 : 1;
            line.setArrowSide(values[(line.getArrowSide().ordinal() + step) % values.length]);
            requestRebuild();
        }).bounds(x, y, 26, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "line.arrow_side", Component.translatable(KEY + "arrow_side." + line.getArrowSide().getName())))).build());
        side.active = line.getArrow().isVisible();
        x += 28;

        addRenderableWidget(Button.builder(Component.literal("✕"), b -> {
            data.getLines().remove(index);
            requestRebuild();
        }).bounds(x, y, 20, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "line.remove"))).build());
        x += 22;

        Button up = addRenderableWidget(Button.builder(Component.literal("↑"), b -> {
            HighwaySignLine previous = data.getLines().get(index - 1);
            data.getLines().set(index - 1, line);
            data.getLines().set(index, previous);
            requestRebuild();
        }).bounds(x, y, 20, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + "line.move_up"))).build());
        up.active = index > 0;
    }

    /**
     * A button to pick an optional color of a line. Click opens the color picker, shift-click resets the color.
     * @param unsetLabel Shown on the button while no color is set.
     * @param current The current color or {@link HighwaySignLine#NO_COLOR}.
     * @param initial The color the picker starts with if no color is set.
     * @param details Shown after the color in the tooltip if a color is set. Can be {@code null}.
     * @param option Creates the additional setting shown in the color picker.
     */
    private void addLineColorButton(int x, int y, String unsetLabel, String tooltipKey, int current, int initial, IntConsumer setter,
        Component details, Supplier<ColorPickerScreen.Option<?>> option) {
        final boolean isSet = current != HighwaySignLine.NO_COLOR;
        MutableComponent colorName = isSet ? Component.literal(String.format("#%06X", current & 0xFFFFFF)) : Component.translatable(KEY + tooltipKey + ".none");
        if (isSet && details != null) {
            colorName.append(", ").append(details);
        }
        addRenderableWidget(Button.builder(isSet ? Component.empty() : Component.literal(unsetLabel), b -> {
            if (hasShiftDown()) {
                setter.accept(HighwaySignLine.NO_COLOR);
                requestRebuild();
                return;
            }
            openColorPicker(isSet ? current : initial, setter, option.get());
        }).bounds(x, y, SWATCH_SIZE, WIDGET_HEIGHT).tooltip(Tooltip.create(Component.translatable(KEY + tooltipKey, colorName))).build());
        if (isSet) {
            swatches.add(new Swatch(x, y, current, false));
        }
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

    private static String alignmentSymbol(TextAlignment alignment) {
        return switch (alignment) {
            case LEFT -> "⇤";
            case RIGHT -> "⇥";
            default -> "↔";
        };
    }

    private static String arrowSideSymbol(ArrowSide side) {
        return switch (side) {
            case RIGHT -> "\u25A1\u25B6";
            case LEFT_OF_TEXT -> "\u25C0T";
            case RIGHT_OF_TEXT -> "T\u25B6";
            default -> "\u25C0\u25A1";
        };
    }

    private static String arrowSymbol(HighwayArrow arrow) {
        return switch (arrow) {
            case UP -> "↑";
            case UP_LEFT -> "↖";
            case UP_RIGHT -> "↗";
            case LEFT -> "←";
            case RIGHT -> "→";
            case DOWN -> "↓";
            case DOWN_LEFT -> "↙";
            case DOWN_RIGHT -> "↘";
            case EXIT_LEFT -> "↰";
            case EXIT_RIGHT -> "↱";
            default -> "-";
        };
    }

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
        setStatus(Component.translatable(KEY + statusKey), false);
    }

    private void setStatus(Component text, boolean error) {
        status = text;
        statusIsError = error;
        requestRebuild();
    }

    private void save() {
        if (waitingForServer) {
            return;
        }
        waitingForServer = true;
        waitTicks = 0;
        setStatus(Component.translatable(KEY + "saving"), false);
        ModNetworkManager.CHANNEL.sendToServer(new HighwaySignPacket(anchor, data.copy()));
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
        if (waitingForServer && ++waitTicks > SERVER_TIMEOUT_TICKS) {
            waitingForServer = false;
            setStatus(Component.translatable(KEY + "error.timeout"), true);
        }
        if (minecraft != null && minecraft.level != null && !(minecraft.level.getBlockEntity(anchor) instanceof HighwaySignBlockEntity)) {
            onClose();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseY >= linesTop() && data.getLines().size() > visibleLines) {
            scrollOffset = Math.max(0, Math.min(data.getLines().size() - visibleLines, scrollOffset - (int)Math.signum(delta)));
            requestRebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (needsRebuild) {
            needsRebuild = false;
            rebuildWidgets();
        }

        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 5, TEXT_COLOR);
        renderPreview(graphics);

        for (Label label : labels) {
            graphics.drawString(font, label.text(), label.x(), label.y(), TEXT_COLOR);
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        for (Swatch swatch : swatches) {
            graphics.fill(swatch.x() + 3, swatch.y() + 3, swatch.x() + SWATCH_SIZE - 3, swatch.y() + WIDGET_HEIGHT - 3, swatch.color());
            if (swatch.selected()) {
                graphics.renderOutline(swatch.x() + 1, swatch.y() + 1, SWATCH_SIZE - 2, WIDGET_HEIGHT - 2, 0xFFFFFFFF);
            }
        }

        if (data.getLines().size() > visibleLines) {
            Component scroll = Component.literal((scrollOffset + 1) + "-" + Math.min(data.getLines().size(), scrollOffset + visibleLines) + " / " + data.getLines().size());
            graphics.drawString(font, scroll, left() + CONTENT_WIDTH - font.width(scroll), 5, 0xFFA0A0A0);
        }

        if (status != null) {
            graphics.drawCenteredString(font, status, width / 2, height - 36, statusIsError ? STATUS_COLOR : TEXT_COLOR);
        }
    }

    private void renderPreview(GuiGraphics graphics) {
        final float pixelsPerBlock = Math.min(48.0f, Math.min((float)CONTENT_WIDTH / data.getWidth(), (float)PREVIEW_HEIGHT / data.getHeight()));
        final int w = Math.round(data.getWidth() * pixelsPerBlock);
        final int h = Math.round(data.getHeight() * pixelsPerBlock);
        HighwaySignPreview.draw(graphics, font, data, (width - w) / 2, PREVIEW_TOP + (PREVIEW_HEIGHT - h) / 2, pixelsPerBlock);
    }
}
