package dev.remake1.tchighwaysigns.data;

import java.util.Arrays;

/**
 * The part of a line of a highway sign that is covered by its highlight color. The ids are stored in NBT.
 */
public enum HighlightArea implements TranslatableEnum {
    /** A box around the text and symbols. */
    TEXT(0, "text"),
    /** A box around the text, the symbols and the arrow, including the space between them. */
    TEXT_AND_ARROW(1, "text_and_arrow"),
    /** A band from the left to the right side of the sign, inside of the border. */
    FULL_WIDTH(2, "full_width");

    private final int id;
    private final String name;

    private HighlightArea(int id, String name) {
        this.id = id;
        this.name = name;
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
        return "highlight_area";
    }

    public static HighlightArea getById(int id) {
        return Arrays.stream(values()).filter(x -> x.getId() == id).findFirst().orElse(TEXT);
    }
}
