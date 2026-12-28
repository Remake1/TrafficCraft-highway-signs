package dev.remake1.tchighwaysigns.data;

import java.util.Arrays;

import dev.remake1.tchighwaysigns.HighwaySigns;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/**
 * The font of a highway sign. The ids are stored in NBT.
 * <p>
 * The fonts are defined in {@code assets/tchighwaysigns/font/}. Their sizes are tuned so that capital letters start at
 * y = 0 and are {@value HighwaySignLayout#GLYPH_HEIGHT} font pixels high, like those of the default font of Minecraft.
 * The layout relies on this.
 * </p>
 */
public enum HighwaySignFont implements TranslatableEnum {
    /** The default font of Minecraft. Each glyph is followed by 1 pixel of space. */
    PIXEL(0, "pixel", Style.DEFAULT_FONT, Style.DEFAULT_FONT, 0, 1),
    /** USA. Route shields use the narrower series D instead of series E modified. */
    ROADGEEK(1, "roadgeek", font("roadgeek"), font("roadgeek_label"), 0.75f, 0.75f),
    /** Germany. */
    DIN_1451(2, "din_1451", font("din_1451"), font("din_1451"), 0.4f, 0.4f),
    /** Russia. */
    RUSSIAN_ROAD_SIGN(3, "russian_road_sign", font("russian_road_sign"), font("russian_road_sign"), 0.8f, 0.8f),
    /** Ukraine. */
    ROAD_UA(5, "road_ua", font("road_ua"), font("road_ua"), 0.55f, 0.5f),
    OVERPASS(4, "overpass", font("overpass"), font("overpass"), 0.55f, 0.55f);

    private final int id;
    private final String name;
    private final Style textStyle;
    private final Style labelStyle;
    private final float leadingSpace;
    private final float trailingSpace;

    private HighwaySignFont(int id, String name, ResourceLocation textFont, ResourceLocation labelFont, float leadingSpace, float trailingSpace) {
        this.id = id;
        this.name = name;
        this.textStyle = Style.EMPTY.withFont(textFont);
        this.labelStyle = Style.EMPTY.withFont(labelFont);
        this.leadingSpace = leadingSpace;
        this.trailingSpace = trailingSpace;
    }

    private static ResourceLocation font(String path) {
        return ResourceLocation.fromNamespaceAndPath(HighwaySigns.MOD_ID, path);
    }

    public int getId() {
        return id;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getTranslationGroup() {
        return "highway_sign_font";
    }

    /** @return The text of a line in this font. */
    public Component format(String text) {
        return Component.literal(text).withStyle(textStyle);
    }

    /** @return The text of a route shield in this font. */
    public Component formatLabel(String text) {
        return Component.literal(text).withStyle(labelStyle);
    }

    /** @return The average empty space left of the first glyph that is part of the width of a text, in font pixels. */
    public float getLeadingSpace() {
        return leadingSpace;
    }

    /** @return The average empty space right of the last glyph that is part of the width of a text, in font pixels. */
    public float getTrailingSpace() {
        return trailingSpace;
    }

    public static HighwaySignFont getById(int id) {
        return Arrays.stream(values()).filter(x -> x.getId() == id).findFirst().orElse(PIXEL);
    }
}
