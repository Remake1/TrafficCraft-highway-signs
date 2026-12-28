package dev.remake1.tchighwaysigns.data;

import net.minecraft.resources.ResourceLocation;

/**
 * A predefined highway sign that can be loaded into the sign editor.
 * Defined by resource packs in {@code assets/<namespace>/highway_sign_templates/<path>.json}, so it only exists on clients.
 * @param category Groups templates in the template picker. Categories have the same names as those of {@link HighwaySymbol}s.
 * @param data The content of the sign. Shared by everyone who uses the template, so it must not be changed.
 */
public record HighwaySignTemplate(ResourceLocation id, String category, HighwaySignData data) {

    public String getTranslationKey() {
        return "highway_sign_template." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }
}
