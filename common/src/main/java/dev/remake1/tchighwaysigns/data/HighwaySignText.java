package dev.remake1.tchighwaysigns.data;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.remake1.tchighwaysigns.HighwaySigns;
import net.minecraft.resources.ResourceLocation;

/**
 * Symbols are part of the plain text of a line: <code>{symbol}</code> or <code>{symbol|label}</code>, for example
 * <code>{us_interstate|95} North {airport}</code>. The namespace of the symbol is optional for symbols of this mod.
 * Everything that is not a known symbol stays normal text, so signs never lose content if a resource pack is missing.
 */
public final class HighwaySignText {

    public static final int MAX_LABEL_LENGTH = 12;

    private static final Pattern SYMBOL = Pattern.compile("\\{(?:([a-z0-9_.-]+):)?([a-z0-9_./-]+)(?:\\|([^{}|]{0," + MAX_LABEL_LENGTH + "}))?\\}");

    /** Either text ({@code symbol} is {@code null}) or a symbol, whose label is in {@code text}. */
    public static record Part(HighwaySymbol symbol, String text) {
        public boolean isSymbol() {
            return symbol != null;
        }
    }

    private HighwaySignText() {}

    /** @param symbols Returns the symbol with the given id or {@code null} if it does not exist. */
    public static List<Part> parse(String text, Function<ResourceLocation, HighwaySymbol> symbols) {
        if (text.isEmpty()) {
            return List.of();
        }
        List<Part> parts = new ArrayList<>();
        Matcher matcher = SYMBOL.matcher(text);
        int textStart = 0;
        while (matcher.find()) {
            String namespace = matcher.group(1) == null ? HighwaySigns.MOD_ID : matcher.group(1);
            ResourceLocation id = ResourceLocation.tryBuild(namespace, matcher.group(2));
            HighwaySymbol symbol = id == null ? null : symbols.apply(id);
            if (symbol == null) {
                continue; // Unknown: remains part of the surrounding text.
            }
            if (matcher.start() > textStart) {
                parts.add(new Part(null, text.substring(textStart, matcher.start())));
            }
            String label = symbol.hasLabel() && matcher.group(3) != null ? matcher.group(3).trim() : "";
            parts.add(new Part(symbol, label));
            textStart = matcher.end();
        }
        if (textStart < text.length()) {
            parts.add(new Part(null, text.substring(textStart)));
        }
        return parts;
    }

    /** @return The text that shows the given symbol. */
    public static String format(HighwaySymbol symbol, String label) {
        ResourceLocation id = symbol.id();
        String name = id.getNamespace().equals(HighwaySigns.MOD_ID) ? id.getPath() : id.toString();
        return symbol.hasLabel() && !label.isEmpty() ? "{" + name + "|" + label + "}" : "{" + name + "}";
    }
}
