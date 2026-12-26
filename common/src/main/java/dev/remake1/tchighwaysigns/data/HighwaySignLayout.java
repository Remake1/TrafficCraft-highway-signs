package dev.remake1.tchighwaysigns.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import dev.remake1.tchighwaysigns.data.HighwaySignLine.ArrowSide;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;

/**
 * Pre-computed positions and sizes of all elements of a highway sign. Shared by the in-world renderer and the
 * editor preview, so both look identical.
 * <p>
 * All values are in block units. The origin is the top left corner of the front face of the sign, x points to
 * the right and y points down.
 * </p>
 * This class has no client dependencies: text measurement is passed in as a function.
 */
public final class HighwaySignLayout {

    /** Distance between the sign border and its content. */
    public static final float PADDING = 2.0f / 16.0f;
    /** Width of the border of the sign, see {@code tools/generate_sign_models.py}. */
    public static final float BORDER_WIDTH = 1.0f / 16.0f;
    /** Size of one font pixel in blocks at line scale 1.0. */
    public static final float FONT_PIXEL = 1.0f / 32.0f;
    /** Vertical space of a line relative to the font line height. */
    public static final float LINE_SPACING = 1.15f;
    /** Size of an arrow relative to the font line height. */
    public static final float ARROW_SIZE = 1.0f;
    /** Gap between arrow and text relative to the arrow size. */
    public static final float ARROW_GAP = 0.25f;
    /** Height of the visible glyphs in font pixels. */
    public static final float GLYPH_HEIGHT = 7.0f;
    /** Space between the text and the edge of its background box, in font pixels. */
    public static final float HIGHLIGHT_PADDING = 2.0f;

    /** Horizontal space between a symbol and the text or symbol next to it, in font pixels. */
    public static final float SYMBOL_GAP = 2.0f;
    /** Vertical space above and below a symbol, in font pixels. */
    public static final float SYMBOL_PADDING = 0.75f;

    /** A piece of text of a line, including its font. {@code x} is its left position. */
    public static record TextRun(Component text, float x) {}

    /**
     * A symbol of a line. {@code x}/{@code y} are the top left corner.
     * @param label The text including its font, or {@code null} if there is none.
     * @param cap Width of the left and right end that are not stretched, or 0 to scale the whole texture.
     * @param labelScale Size of a font pixel of the label.
     */
    public static record SymbolRun(HighwaySymbol symbol, ResourceLocation texture, float x, float y, float width, float height, float cap,
        Component label, float labelX, float labelY, float labelScale) {

        public boolean hasLabel() {
            return label != null;
        }

        /**
         * @param x Left position.
         * @param centerY Vertical center.
         * @param pixel Size of a font pixel.
         */
        public static SymbolRun create(HighwaySymbol symbol, String label, float x, float centerY, float pixel, HighwaySignFont font, ToDoubleFunction<FormattedText> textWidth) {
            final HighwaySymbol.Variant variant = symbol.getVariant(label);
            final float width = symbol.getWidth(label, font, textWidth);
            final float top = centerY - symbol.height() * pixel / 2.0f;
            float labelX = 0;
            float labelY = 0;
            float labelScale = 0;
            Component labelText = null;
            if (symbol.hasLabel() && !label.isEmpty()) {
                // Labels that are too long for the symbol shrink and stay centered.
                final float labelWidth = HighwaySymbol.visibleWidth(label, font, textWidth);
                final float scale = Math.min(symbol.getLabelScale(), (width - 2 * symbol.label().margin()) / labelWidth);
                labelScale = scale * pixel;
                labelText = font.formatLabel(label);
                labelX = x + ((width - labelWidth * scale) / 2.0f - font.getLeadingSpace() * scale) * pixel;
                labelY = top + (symbol.label().top() + (symbol.label().height() - GLYPH_HEIGHT * scale) / 2.0f) * pixel;
            }
            return new SymbolRun(symbol, variant.texture(), x, top, width * pixel, symbol.height() * pixel, variant.cap() * pixel, labelText, labelX, labelY, labelScale);
        }
    }

    public static record LineLayout(
        List<TextRun> texts,
        List<SymbolRun> symbols,
        /** Top position of the glyphs. */
        float textY,
        /** Size of a font pixel in blocks. */
        float textScale,
        HighwayArrow arrow,
        float arrowX,
        float arrowY,
        float arrowSize,
        /** Color of the text. */
        int color,
        int arrowColor,
        /** Color of the box behind the line or {@link HighwaySignLine#NO_COLOR} if there is no visible box. */
        int highlightColor,
        float boxX0,
        float boxY0,
        float boxX1,
        float boxY1,
        /** The box without the parts outside of the sign corners, see {@link RoundedCorners#clip}. */
        float[] boxShape
    ) {
        /** @return {@code true} if the line shows anything besides its arrow. */
        public boolean hasContent() {
            return !texts.isEmpty() || !symbols.isEmpty();
        }

        public boolean hasArrow() {
            return arrow.isVisible();
        }

        public boolean hasHighlight() {
            return highlightColor != HighwaySignLine.NO_COLOR;
        }
    }

    /** An arrow of the lane row. {@code x}/{@code y} are the top left corner, {@code size} is width and height. */
    public static record ArrowLayout(HighwayArrow arrow, float x, float y, float size) {}

    /** Maximum size of a lane arrow relative to the width of its lane. */
    public static final float LANE_ARROW_MAX_FILL = 0.8f;

    public static final HighwaySignLayout EMPTY = new HighwaySignLayout(1, 1, List.of(), List.of());

    private final float width;
    private final float height;
    private final List<LineLayout> lines;
    private final List<ArrowLayout> laneArrows;

    private HighwaySignLayout(float width, float height, List<LineLayout> lines, List<ArrowLayout> laneArrows) {
        this.width = width;
        this.height = height;
        this.lines = Collections.unmodifiableList(lines);
        this.laneArrows = Collections.unmodifiableList(laneArrows);
    }

    public float getWidth() {
        return width;
    }

    public float getHeight() {
        return height;
    }

    public List<LineLayout> getLines() {
        return lines;
    }

    /** @return The visible arrows of the lane row, below all lines that don't stick to the bottom of the sign. */
    public List<ArrowLayout> getLaneArrows() {
        return laneArrows;
    }

    public boolean isEmpty() {
        return laneArrows.isEmpty() && lines.stream().noneMatch(x -> x.hasContent() || x.hasArrow() || x.hasHighlight());
    }

    /**
     * @param data The sign content.
     * @param textWidth Returns the width of a text in font pixels, taking its font into account.
     * @param fontLineHeight The height of a font line in font pixels (usually 9).
     * @param symbols Returns the symbol with the given id or {@code null} if it does not exist.
     */
    public static HighwaySignLayout compute(HighwaySignData data, ToDoubleFunction<FormattedText> textWidth, int fontLineHeight, Function<ResourceLocation, HighwaySymbol> symbols) {
        final HighwaySignFont font = data.getFont();
        final float w = data.getWidth();
        final float h = data.getHeight();
        final List<HighwaySignLine> source = data.getLines();
        final float signHeight = h - 2 * PADDING;

        // Lane row: reserves its height first, the lines are laid out in the remaining space.
        final List<HighwayArrow> lanes = data.getLaneArrows();
        float laneRowHeight = 0;
        float laneSize = 0;
        if (lanes.stream().anyMatch(HighwayArrow::isVisible)) {
            laneSize = fontLineHeight * FONT_PIXEL * data.getLaneArrowScale() * ARROW_SIZE;
            laneRowHeight = laneSize * LINE_SPACING;
            if (laneRowHeight > signHeight) {
                laneSize *= signHeight / laneRowHeight;
                laneRowHeight = signHeight;
            }
        }

        // Lines that stick to the bottom are below the lane row. If the last one is a full-width band, there is no
        // gap between the band and the border (or the edge of the sign).
        final float border = data.hasBorder() ? BORDER_WIDTH : 0;
        float bottom = h - PADDING;
        for (HighwaySignLine line : source) {
            if (line.sticksToBottom()) {
                bottom = line.hasHighlight() && line.getHighlightArea() == HighlightArea.FULL_WIDTH ? h - border : h - PADDING;
            }
        }

        final float availableHeight = bottom - PADDING - laneRowHeight;

        // Vertical layout: lines keep their relative sizes, all of them shrink if they don't fit.
        // Symbols can be higher than the text and make their line higher.
        final List<List<HighwaySignText.Part>> parsedLines = new ArrayList<>(source.size());
        final float[] slotPixels = new float[source.size()];
        float totalHeight = 0;
        float stickyHeight = 0;
        for (int i = 0; i < source.size(); i++) {
            final List<HighwaySignText.Part> parts = HighwaySignText.parse(source.get(i).getText(), symbols);
            parsedLines.add(parts);
            slotPixels[i] = Math.max(fontLineHeight * LINE_SPACING, maxSymbolHeight(parts) + 2 * SYMBOL_PADDING);
            final float slotHeight = slotPixels[i] * FONT_PIXEL * source.get(i).getScale();
            totalHeight += slotHeight;
            if (source.get(i).sticksToBottom()) {
                stickyHeight += slotHeight;
            }
        }
        final float fit = totalHeight > availableHeight ? availableHeight / totalHeight : 1.0f;
        float centeredY = PADDING + (availableHeight - totalHeight * fit) / 2.0f;
        float stickyY = bottom - stickyHeight * fit;
        final List<ArrowLayout> laneResult = layoutLanes(lanes, w, stickyY - laneRowHeight, laneRowHeight, laneSize);

        List<LineLayout> result = new ArrayList<>(source.size());
        for (int i = 0; i < source.size(); i++) {
            final HighwaySignLine line = source.get(i);
            final List<HighwaySignText.Part> parts = parsedLines.get(i);
            final float pixel = FONT_PIXEL * line.getScale() * fit;
            final float slotHeight = slotPixels[i] * pixel;
            final float y;
            if (line.sticksToBottom()) {
                y = stickyY;
                stickyY += slotHeight;
            } else {
                y = centeredY;
                centeredY += slotHeight;
            }

            float areaLeft = PADDING;
            float areaRight = w - PADDING;

            final HighwayArrow arrow = line.getArrow();
            final ArrowSide side = line.getArrowSide();
            final float arrowSize = fontLineHeight * pixel * ARROW_SIZE;
            final float arrowSpace = arrow.isVisible() ? arrowSize * (1 + ARROW_GAP) : 0;
            final float arrowY = y + (slotHeight - arrowSize) / 2.0f;
            float arrowX = 0;

            // Arrows at the sign edges reserve their space first, the text is aligned in the remaining area.
            if (arrow.isVisible() && side == ArrowSide.LEFT) {
                arrowX = areaLeft;
                areaLeft += arrowSpace;
            } else if (arrow.isVisible() && side == ArrowSide.RIGHT) {
                arrowX = areaRight - arrowSize;
                areaRight -= arrowSpace;
            }
            final boolean arrowNextToText = arrow.isVisible() && side.isNextToText();

            // Horizontal fit: long lines are scaled down to fit into the available area.
            final float areaWidth = Math.max(0, areaRight - areaLeft);
            final float textAreaWidth = Math.max(0, areaWidth - (arrowNextToText ? arrowSpace : 0));
            final float rawWidth = contentWidth(parts, font, textWidth);
            float textScale = pixel;
            if (rawWidth * textScale > textAreaWidth && rawWidth > 0) {
                textScale = textAreaWidth / rawWidth;
            }
            final float scaledWidth = rawWidth * textScale;

            // Arrows next to the text form a group with the text, which is aligned as a whole.
            final float groupWidth = arrowNextToText ? (rawWidth > 0 ? scaledWidth + arrowSpace : arrowSize) : scaledWidth;
            final float groupX = switch (line.getAlignment()) {
                case LEFT -> areaLeft;
                case RIGHT -> areaRight - groupWidth;
                default -> areaLeft + (areaWidth - groupWidth) / 2.0f;
            };
            float textX = groupX;
            if (arrowNextToText) {
                if (side == ArrowSide.LEFT_OF_TEXT) {
                    arrowX = groupX;
                    textX = groupX + arrowSpace;
                } else {
                    arrowX = groupX + groupWidth - arrowSize;
                }
            }
            final float centerY = y + slotHeight / 2.0f;
            final float textY = centerY - GLYPH_HEIGHT * textScale / 2.0f;

            final List<TextRun> texts = new ArrayList<>();
            final List<SymbolRun> symbolRuns = new ArrayList<>();
            float x = 0;
            for (int p = 0; p < parts.size(); p++) {
                final HighwaySignText.Part part = parts.get(p);
                x += gapBefore(parts, p);
                if (part.isSymbol()) {
                    symbolRuns.add(SymbolRun.create(part.symbol(), part.text(), textX + x * textScale, centerY, textScale, font, textWidth));
                } else {
                    texts.add(new TextRun(font.format(part.text()), textX + x * textScale));
                }
                x += partWidth(part, font, textWidth);
            }

            // Box behind the line. The space around the first and last glyph is already part of the text width.
            final float pad = HIGHLIGHT_PADDING * textScale;
            final boolean startsWithText = parts.isEmpty() || !parts.get(0).isSymbol();
            final boolean endsWithText = parts.isEmpty() || !parts.get(parts.size() - 1).isSymbol();
            final float boxHalfHeight = Math.max(GLYPH_HEIGHT / 2.0f + HIGHLIGHT_PADDING, maxSymbolHeight(parts) / 2.0f + SYMBOL_PADDING) * textScale;
            float boxX0 = textX - pad + (startsWithText ? font.getLeadingSpace() * textScale : 0);
            float boxX1 = textX + scaledWidth + pad - (endsWithText ? font.getTrailingSpace() * textScale : 0);
            float boxY0 = centerY - boxHalfHeight;
            float boxY1 = centerY + boxHalfHeight;
            boolean boxVisible = !parts.isEmpty();

            final float bandLeft = border;
            final float bandRight = w - border;
            if (line.getHighlightArea() == HighlightArea.FULL_WIDTH) {
                // Bands are as high as their line, so the bands of neighbouring lines touch without a gap.
                boxX0 = bandLeft;
                boxX1 = bandRight;
                boxY0 = y;
                boxY1 = y + slotHeight;
                boxVisible = true;
            } else if (line.getHighlightArea() == HighlightArea.TEXT_AND_ARROW && arrow.isVisible()) {
                boxX0 = Math.max(bandLeft, boxVisible ? Math.min(boxX0, arrowX - pad) : arrowX - pad);
                boxX1 = Math.min(bandRight, boxVisible ? Math.max(boxX1, arrowX + arrowSize + pad) : arrowX + arrowSize + pad);
                // The arrow is higher than the text if the text was scaled down to fit into the sign.
                final float halfHeight = Math.max(boxHalfHeight, arrowSize / 2.0f + SYMBOL_PADDING * pixel);
                boxY0 = centerY - halfHeight;
                boxY1 = centerY + halfHeight;
                boxVisible = true;
            }

            final float[] boxShape = data.hasRoundedCorners()
                ? RoundedCorners.clip(w, h, RoundedCorners.RADIUS, border, boxX0, boxY0, boxX1, boxY1)
                : RoundedCorners.box(boxX0, boxY0, boxX1, boxY1);

            result.add(new LineLayout(texts, symbolRuns, textY, textScale, arrow, arrowX, arrowY, arrowSize,
                line.getTextColor(data.getTextColor()), line.getArrowColor(data.getTextColor()),
                boxVisible ? line.getHighlightColor() : HighwaySignLine.NO_COLOR, boxX0, boxY0, boxX1, boxY1, boxShape));
        }
        return new HighwaySignLayout(w, h, result, laneResult);
    }

    /** Distributes the visible lane arrows evenly over the width of the sign. {@code top} and {@code height} are those of the row. */
    private static List<ArrowLayout> layoutLanes(List<HighwayArrow> lanes, float signWidth, float top, float height, float maxSize) {
        final List<ArrowLayout> result = new ArrayList<>(lanes.size());
        final float slot = (signWidth - 2 * PADDING) / Math.max(1, lanes.size());
        final float size = Math.min(maxSize, slot * LANE_ARROW_MAX_FILL);
        for (int i = 0; i < lanes.size(); i++) {
            if (lanes.get(i).isVisible()) {
                result.add(new ArrowLayout(lanes.get(i), PADDING + slot * (i + 0.5f) - size / 2.0f, top + (height - size) / 2.0f, size));
            }
        }
        return result;
    }

    /** @return The height of the highest symbol in font pixels, or 0 if there are no symbols. */
    private static float maxSymbolHeight(List<HighwaySignText.Part> parts) {
        float height = 0;
        for (HighwaySignText.Part part : parts) {
            if (part.isSymbol()) {
                height = Math.max(height, part.symbol().height());
            }
        }
        return height;
    }

    private static float partWidth(HighwaySignText.Part part, HighwaySignFont font, ToDoubleFunction<FormattedText> textWidth) {
        return part.isSymbol() ? part.symbol().getWidth(part.text(), font, textWidth) : (float)textWidth.applyAsDouble(font.format(part.text()));
    }

    /** Two parts next to each other always contain at least one symbol, because text is never split otherwise. */
    private static float gapBefore(List<HighwaySignText.Part> parts, int index) {
        return index > 0 ? SYMBOL_GAP : 0;
    }

    private static float contentWidth(List<HighwaySignText.Part> parts, HighwaySignFont font, ToDoubleFunction<FormattedText> textWidth) {
        float width = 0;
        for (int i = 0; i < parts.size(); i++) {
            width += gapBefore(parts, i) + partWidth(parts.get(i), font, textWidth);
        }
        return width;
    }
}
