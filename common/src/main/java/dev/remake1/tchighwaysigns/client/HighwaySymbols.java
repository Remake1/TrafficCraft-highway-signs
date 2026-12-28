package dev.remake1.tchighwaysigns.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import dev.remake1.tchighwaysigns.HighwaySigns;
import dev.remake1.tchighwaysigns.data.HighwaySignText;
import dev.remake1.tchighwaysigns.data.HighwaySymbol;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads all {@link HighwaySymbol}s from {@code assets/<namespace>/highway_symbols/}. Symbols with errors or missing
 * textures are skipped, signs then show their text instead.
 */
public final class HighwaySymbols extends SimpleJsonResourceReloadListener {

    public static final String DIRECTORY = "highway_symbols";

    private static volatile Map<ResourceLocation, HighwaySymbol> symbols = Map.of();
    private static volatile int version = 0;

    public HighwaySymbols() {
        super(new Gson(), DIRECTORY);
    }

    /** @return The symbol or {@code null} if it does not exist. */
    public static HighwaySymbol get(ResourceLocation id) {
        return symbols.get(id);
    }

    /** @return A number that changes whenever the symbols are reloaded. */
    public static int getVersion() {
        return version;
    }

    /** @return All symbols by category. Categories and symbols are sorted by id. */
    public static Map<String, List<HighwaySymbol>> getByCategory() {
        Map<String, List<HighwaySymbol>> result = new TreeMap<>();
        symbols.values().stream()
            .sorted(Comparator.comparing(HighwaySymbol::id))
            .forEach(x -> result.computeIfAbsent(x.category(), c -> new ArrayList<>()).add(x));
        return result;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, HighwaySymbol> loaded = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                loaded.put(id, parse(id, GsonHelper.convertToJsonObject(json, "symbol"), resourceManager));
            } catch (RuntimeException e) {
                HighwaySigns.LOGGER.error("Skipping invalid highway symbol {}: {}", id, e.getMessage());
            }
        });
        symbols = Map.copyOf(loaded);
        version++;
        HighwaySigns.LOGGER.info("Loaded {} highway symbols", loaded.size());
    }

    private static HighwaySymbol parse(ResourceLocation id, JsonObject json, ResourceManager resourceManager) {
        HighwaySymbol.Label label = json.has("label") ? parseLabel(GsonHelper.getAsJsonObject(json, "label")) : null;

        JsonArray variantsJson = GsonHelper.getAsJsonArray(json, "variants");
        List<HighwaySymbol.Variant> variants = new ArrayList<>(variantsJson.size());
        for (JsonElement element : variantsJson) {
            variants.add(parseVariant(GsonHelper.convertToJsonObject(element, "variant"), resourceManager));
        }
        if (variants.isEmpty()) {
            throw new JsonParseException("'variants' must not be empty");
        }
        variants.sort(Comparator.comparingInt(HighwaySymbol.Variant::maxLabelLength));

        if (label != null && variants.stream().anyMatch(x -> x.width() <= 2 * label.margin())) {
            throw new JsonParseException("The label margin leaves no space for the label");
        }
        return new HighwaySymbol(id, GsonHelper.getAsString(json, "category", "other"), getSize(json, "height"),
            GsonHelper.getAsBoolean(json, "tint", false), label, List.copyOf(variants));
    }

    private static HighwaySymbol.Label parseLabel(JsonObject json) {
        String example = GsonHelper.getAsString(json, "example", "1");
        if (example.length() > HighwaySignText.MAX_LABEL_LENGTH) {
            throw new JsonParseException("'example' is longer than " + HighwaySignText.MAX_LABEL_LENGTH + " characters");
        }
        return new HighwaySymbol.Label(parseColor(GsonHelper.getAsString(json, "color", "#FFFFFF")), GsonHelper.getAsFloat(json, "margin", 2.0f),
            GsonHelper.getAsFloat(json, "top"), getSize(json, "height"), GsonHelper.getAsString(json, "prefix", ""), example);
    }

    /** @return The opaque ARGB color of a {@code #RRGGBB} text. */
    static int parseColor(String color) {
        if (!color.matches("#[0-9a-fA-F]{6}")) {
            throw new JsonParseException("Invalid color '" + color + "', expected #RRGGBB");
        }
        return 0xFF000000 | Integer.parseInt(color.substring(1), 16);
    }

    private static HighwaySymbol.Variant parseVariant(JsonObject json, ResourceManager resourceManager) {
        ResourceLocation texture = ResourceLocation.tryParse(GsonHelper.getAsString(json, "texture"));
        if (texture == null || resourceManager.getResource(texture.withPath(x -> "textures/" + x + ".png")).isEmpty()) {
            throw new JsonParseException("Missing texture '" + GsonHelper.getAsString(json, "texture") + "'");
        }
        float width = getSize(json, "width");
        float cap = GsonHelper.getAsFloat(json, "cap", 0.0f);
        if (cap < 0 || cap * 2 > width) {
            throw new JsonParseException("'cap' must be between 0 and half of the width");
        }
        return new HighwaySymbol.Variant(GsonHelper.getAsInt(json, "max_label", Integer.MAX_VALUE), texture, width, cap);
    }

    private static float getSize(JsonObject json, String key) {
        float value = GsonHelper.getAsFloat(json, key);
        if (!(value > 0 && value <= 64)) {
            throw new JsonParseException("'" + key + "' must be between 0 and 64");
        }
        return value;
    }
}
