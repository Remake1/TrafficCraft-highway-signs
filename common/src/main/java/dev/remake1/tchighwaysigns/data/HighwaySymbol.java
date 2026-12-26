package dev.remake1.tchighwaysigns.data;

import java.util.List;
import java.util.function.ToDoubleFunction;

import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;

/**
 * A symbol that can be used inside the text of a highway sign line, e.g. a route shield or a pictogram.
 * Defined by resource packs in {@code assets/<namespace>/highway_symbols/<path>.json}, so it only exists on clients.
 * <p>
 * All sizes are in font pixels: a capital letter is {@value HighwaySignLayout#GLYPH_HEIGHT} pixels high.
 * </p>
 * @param category Groups symbols in the symbol picker.
 * @param tint {@code true} to multiply the texture with the text color of the line.
 * @param label The text area of a route shield or {@code null} if the symbol has no label.
 * @param variants At least one variant, ordered by {@link Variant#maxLabelLength()}.
 */
public record HighwaySymbol(ResourceLocation id, String category, float height, boolean tint, Label label, List<Variant> variants) {

    /**
     * @param color Color of the label (opaque ARGB).
     * @param margin Space left and right of the label.
     * @param top Distance between the top of the symbol and the top of the label.
     * @param height Height of a capital letter of the label.
     * @param prefix Added by the symbol picker if only a number is entered, e.g. {@code "A"}.
     * @param example The label used by the symbol picker if nothing is entered.
     */
    public static record Label(int color, float margin, float top, float height, String prefix, String example) {}

    /**
     * @param maxLabelLength Labels up to this length use this variant.
     * @param texture Sprite in the block atlas.
     * @param width Width of the symbol, or its minimum width if it is stretchable.
     * @param cap Width of the left and right end of a stretchable symbol. These ends keep their size while the part
     *     between them grows with the label. 0 if the symbol has a fixed width.
     */
    public static record Variant(int maxLabelLength, ResourceLocation texture, float width, float cap) {}

    public boolean hasLabel() {
        return label != null;
    }

    /** @return The first variant with enough space for the label, or the last one if none has. */
    public Variant getVariant(String labelText) {
        for (Variant variant : variants) {
            if (labelText.length() <= variant.maxLabelLength()) {
                return variant;
            }
        }
        return variants.get(variants.size() - 1);
    }

    /** @return The width of this symbol with the given label, in font pixels. */
    public float getWidth(String labelText, HighwaySignFont font, ToDoubleFunction<FormattedText> textWidth) {
        Variant variant = getVariant(labelText);
        if (label == null || labelText.isEmpty() || variant.cap() <= 0) {
            return variant.width();
        }
        return Math.max(variant.width(), visibleWidth(labelText, font, textWidth) * getLabelScale() + 2 * label.margin());
    }

    /** @return The scale of the label if it does not have to shrink to fit. */
    public float getLabelScale() {
        return label == null ? 1.0f : label.height() / HighwaySignLayout.GLYPH_HEIGHT;
    }

    /** The width of a text contains space before the first and after the last glyph, which must be ignored to center a label. */
    static float visibleWidth(String text, HighwaySignFont font, ToDoubleFunction<FormattedText> textWidth) {
        return Math.max(1, (float)textWidth.applyAsDouble(font.formatLabel(text)) - font.getLeadingSpace() - font.getTrailingSpace());
    }

    public String getTranslationKey() {
        return "highway_symbol." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    public static String getCategoryTranslationKey(String category) {
        return "highway_symbol_category." + category;
    }
}
