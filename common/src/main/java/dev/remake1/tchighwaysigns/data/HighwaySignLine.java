package dev.remake1.tchighwaysigns.data;

import java.util.Locale;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * A single line of a highway sign: text (which can contain symbols, see {@link HighwaySignText}) plus an optional direction arrow.
 */
public class HighwaySignLine {

    /** Includes the text of symbols, see {@link HighwaySignText}. */
    public static final int MAX_TEXT_LENGTH = 128;
    public static final float MIN_SCALE = 0.5f;
    public static final float MAX_SCALE = 2.0f;
    public static final float SCALE_STEP = 0.25f;

    private static final String NBT_TEXT = "Text";
    private static final String NBT_SCALE = "Scale";
    private static final String NBT_ALIGN = "Align";
    private static final String NBT_ARROW = "Arrow";
    private static final String NBT_ARROW_SIDE = "ArrowSide";
    private static final String NBT_TEXT_COLOR = "TextColor";
    private static final String NBT_HIGHLIGHT = "Highlight";
    private static final String NBT_HIGHLIGHT_AREA = "HighlightArea";
    private static final String NBT_ARROW_LINE_COLOR = "ArrowLineColor";
    private static final String NBT_STICK_TO_BOTTOM = "StickToBottom";
    /** Legacy (before {@link #NBT_ARROW_SIDE}): only left or right edge. */
    private static final String NBT_ARROW_RIGHT = "ArrowRight";

    public enum ArrowSide {
        /** At the left edge of the sign. */
        LEFT,
        /** At the right edge of the sign. */
        RIGHT,
        /** Directly left of the text. */
        LEFT_OF_TEXT,
        /** Directly right of the text. */
        RIGHT_OF_TEXT;

        public boolean isNextToText() {
            return this == LEFT_OF_TEXT || this == RIGHT_OF_TEXT;
        }

        /** @return The name used in translation keys and templates, e.g. {@code left_of_text}. */
        public String getName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static ArrowSide getByIndex(int index) {
            return index >= 0 && index < values().length ? values()[index] : LEFT;
        }
    }

    private String text;
    private float scale;
    private TextAlignment alignment;
    private HighwayArrow arrow;
    private ArrowSide arrowSide;
    /** Text color of this line or {@link #NO_COLOR} to use the text color of the sign. */
    private int textColor = NO_COLOR;
    /** Whether the arrow has the text color of this line instead of the text color of the sign. */
    private boolean arrowUsesLineColor = true;
    /** Background color of the {@link #highlightArea} of this line or {@link #NO_COLOR} for no background. */
    private int highlightColor = NO_COLOR;
    private HighlightArea highlightArea = HighlightArea.TEXT;
    /** Whether this line is at the bottom of the sign instead of being centered together with the other lines. */
    private boolean stickToBottom = false;

    /** Valid colors are always opaque, so 0 can be used as "not set". */
    public static final int NO_COLOR = 0;

    public HighwaySignLine(String text, float scale, TextAlignment alignment, HighwayArrow arrow, ArrowSide arrowSide) {
        this.text = text == null ? "" : text;
        this.scale = scale;
        this.alignment = alignment == null ? TextAlignment.CENTER : alignment;
        this.arrow = arrow == null ? HighwayArrow.NONE : arrow;
        this.arrowSide = arrowSide == null ? ArrowSide.LEFT : arrowSide;
    }

    public HighwaySignLine() {
        this("", 1.0f, TextAlignment.CENTER, HighwayArrow.NONE, ArrowSide.LEFT);
    }

    public HighwaySignLine copy() {
        HighwaySignLine line = new HighwaySignLine(text, scale, alignment, arrow, arrowSide);
        line.textColor = textColor;
        line.arrowUsesLineColor = arrowUsesLineColor;
        line.highlightColor = highlightColor;
        line.highlightArea = highlightArea;
        line.stickToBottom = stickToBottom;
        return line;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text == null ? "" : text;
    }

    public float getScale() {
        return scale;
    }

    public void setScale(float scale) {
        this.scale = scale;
    }

    public TextAlignment getAlignment() {
        return alignment;
    }

    public void setAlignment(TextAlignment alignment) {
        this.alignment = alignment;
    }

    public HighwayArrow getArrow() {
        return arrow;
    }

    public void setArrow(HighwayArrow arrow) {
        this.arrow = arrow;
    }

    public ArrowSide getArrowSide() {
        return arrowSide;
    }

    public void setArrowSide(ArrowSide arrowSide) {
        this.arrowSide = arrowSide;
    }

    public boolean hasCustomTextColor() {
        return textColor != NO_COLOR;
    }

    /** @return The custom text color of this line or {@link #NO_COLOR}. */
    public int getCustomTextColor() {
        return textColor;
    }

    /** @return The text color of this line, or {@code signTextColor} if the line has no own text color. */
    public int getTextColor(int signTextColor) {
        return hasCustomTextColor() ? textColor : signTextColor;
    }

    /** @param color The text color or {@link #NO_COLOR} to use the text color of the sign. */
    public void setTextColor(int color) {
        this.textColor = color == NO_COLOR ? NO_COLOR : color | 0xFF000000;
    }

    public boolean arrowUsesLineColor() {
        return arrowUsesLineColor;
    }

    /** @param arrowUsesLineColor {@code false} to always show the arrow in the text color of the sign. */
    public void setArrowUsesLineColor(boolean arrowUsesLineColor) {
        this.arrowUsesLineColor = arrowUsesLineColor;
    }

    /** @return The color of the arrow of this line. */
    public int getArrowColor(int signTextColor) {
        return arrowUsesLineColor ? getTextColor(signTextColor) : signTextColor;
    }

    public boolean hasHighlight() {
        return highlightColor != NO_COLOR;
    }

    /** @return The background color of the {@link #getHighlightArea() highlight area} or {@link #NO_COLOR}. */
    public int getHighlightColor() {
        return highlightColor;
    }

    /** @param color The background color of the highlight area or {@link #NO_COLOR} for no background. */
    public void setHighlightColor(int color) {
        this.highlightColor = color == NO_COLOR ? NO_COLOR : color | 0xFF000000;
    }

    public HighlightArea getHighlightArea() {
        return highlightArea;
    }

    public void setHighlightArea(HighlightArea highlightArea) {
        this.highlightArea = highlightArea == null ? HighlightArea.TEXT : highlightArea;
    }

    public boolean sticksToBottom() {
        return stickToBottom;
    }

    /** @param stickToBottom {@code true} to place this line at the bottom of the sign, below all other lines and the lane arrows. */
    public void setStickToBottom(boolean stickToBottom) {
        this.stickToBottom = stickToBottom;
    }

    /** Clamps all values into their valid ranges. Must be called on data received from clients. */
    public void sanitize() {
        if (text.length() > MAX_TEXT_LENGTH) {
            text = text.substring(0, MAX_TEXT_LENGTH);
        }
        // Strip formatting codes, they are not supported on highway signs.
        text = text.replace("§", "");
        if (Float.isNaN(scale)) {
            scale = 1.0f;
        }
        scale = Mth.clamp(scale, MIN_SCALE, MAX_SCALE);
        setTextColor(textColor);
        setHighlightColor(highlightColor);
    }

    public CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        nbt.putString(NBT_TEXT, text);
        nbt.putFloat(NBT_SCALE, scale);
        nbt.putByte(NBT_ALIGN, (byte)alignment.getId());
        nbt.putByte(NBT_ARROW, (byte)arrow.getId());
        nbt.putByte(NBT_ARROW_SIDE, (byte)arrowSide.ordinal());
        if (hasCustomTextColor()) nbt.putInt(NBT_TEXT_COLOR, textColor);
        nbt.putBoolean(NBT_ARROW_LINE_COLOR, arrowUsesLineColor);
        if (hasHighlight()) nbt.putInt(NBT_HIGHLIGHT, highlightColor);
        nbt.putByte(NBT_HIGHLIGHT_AREA, (byte)highlightArea.getId());
        if (stickToBottom) nbt.putBoolean(NBT_STICK_TO_BOTTOM, true);
        return nbt;
    }

    public static HighwaySignLine fromNbt(CompoundTag nbt) {
        HighwaySignLine line = new HighwaySignLine(
            nbt.getString(NBT_TEXT),
            nbt.contains(NBT_SCALE) ? nbt.getFloat(NBT_SCALE) : 1.0f,
            TextAlignment.getById(nbt.getByte(NBT_ALIGN)),
            HighwayArrow.getById(nbt.getByte(NBT_ARROW)),
            nbt.contains(NBT_ARROW_SIDE) ? ArrowSide.getByIndex(nbt.getByte(NBT_ARROW_SIDE)) : (nbt.getBoolean(NBT_ARROW_RIGHT) ? ArrowSide.RIGHT : ArrowSide.LEFT)
        );
        line.setTextColor(nbt.getInt(NBT_TEXT_COLOR));
        // Arrows of older signs always had the text color of the sign. Keep their look if the line has another color.
        line.setArrowUsesLineColor(nbt.contains(NBT_ARROW_LINE_COLOR) ? nbt.getBoolean(NBT_ARROW_LINE_COLOR) : !line.hasCustomTextColor());
        line.setHighlightColor(nbt.getInt(NBT_HIGHLIGHT));
        line.setHighlightArea(HighlightArea.getById(nbt.getByte(NBT_HIGHLIGHT_AREA)));
        line.setStickToBottom(nbt.getBoolean(NBT_STICK_TO_BOTTOM));
        return line;
    }
}
