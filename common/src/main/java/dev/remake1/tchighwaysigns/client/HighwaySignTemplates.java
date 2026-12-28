package dev.remake1.tchighwaysigns.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import dev.remake1.tchighwaysigns.HighwaySigns;
import dev.remake1.tchighwaysigns.data.HighlightArea;
import dev.remake1.tchighwaysigns.data.HighwayArrow;
import dev.remake1.tchighwaysigns.data.HighwaySignData;
import dev.remake1.tchighwaysigns.data.HighwaySignFont;
import dev.remake1.tchighwaysigns.data.HighwaySignLine;
import dev.remake1.tchighwaysigns.data.HighwaySignLine.ArrowSide;
import dev.remake1.tchighwaysigns.data.HighwaySignTemplate;
import dev.remake1.tchighwaysigns.data.TextAlignment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads all {@link HighwaySignTemplate}s from {@code assets/<namespace>/highway_sign_templates/}. Templates with errors
 * are skipped.
 */
public final class HighwaySignTemplates extends SimpleJsonResourceReloadListener {

    public static final String DIRECTORY = "highway_sign_templates";

    /** Shown before all other categories. */
    private static final String FIRST_CATEGORY = "usa";
    private static final Comparator<String> CATEGORY_ORDER = Comparator.comparing((String x) -> !x.equals(FIRST_CATEGORY)).thenComparing(Comparator.naturalOrder());

    private static volatile Map<String, List<HighwaySignTemplate>> templates = Map.of();

    public HighwaySignTemplates() {
        super(new Gson(), DIRECTORY);
    }

    /** @return All templates by category. Templates are sorted by id, categories too, except that the USA comes first. */
    public static Map<String, List<HighwaySignTemplate>> getByCategory() {
        return templates;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        List<HighwaySignTemplate> loaded = new ArrayList<>();
        files.forEach((id, json) -> {
            try {
                loaded.add(parse(id, GsonHelper.convertToJsonObject(json, "template")));
            } catch (RuntimeException e) {
                HighwaySigns.LOGGER.error("Skipping invalid highway sign template {}: {}", id, e.getMessage());
            }
        });
        templates = loaded.stream()
            .sorted(Comparator.comparing(HighwaySignTemplate::id))
            .collect(Collectors.groupingBy(HighwaySignTemplate::category, () -> new TreeMap<>(CATEGORY_ORDER), Collectors.toUnmodifiableList()));
        HighwaySigns.LOGGER.info("Loaded {} highway sign templates", loaded.size());
    }

    private static HighwaySignTemplate parse(ResourceLocation id, JsonObject json) {
        HighwaySignData data = new HighwaySignData();
        data.setSize(
            (int)getInRange(json, "width", HighwaySignData.MIN_WIDTH, HighwaySignData.MAX_WIDTH),
            (int)getInRange(json, "height", HighwaySignData.MIN_HEIGHT, HighwaySignData.MAX_HEIGHT)
        );
        if (json.has("background")) data.setBackgroundColor(getColor(json, "background"));
        if (json.has("text_color")) data.setTextColor(getColor(json, "text_color"));
        data.setBorder(GsonHelper.getAsBoolean(json, "border", true));
        data.setRoundedCorners(GsonHelper.getAsBoolean(json, "rounded_corners", false));
        if (json.has("font")) data.setFont(getEnum(json, "font", HighwaySignFont.values(), HighwaySignFont::getName));

        for (JsonElement element : GsonHelper.getAsJsonArray(json, "lines", new JsonArray())) {
            if (!data.canAddLine()) {
                throw new JsonParseException("Only " + data.getMaxLines() + " lines fit on a sign with a height of " + data.getHeight());
            }
            data.getLines().add(parseLine(GsonHelper.convertToJsonObject(element, "line")));
        }

        for (JsonElement element : GsonHelper.getAsJsonArray(json, "lanes", new JsonArray())) {
            if (!data.canAddLane()) {
                throw new JsonParseException("A sign can only have " + HighwaySignData.MAX_LANES + " lanes");
            }
            data.getLaneArrows().add(getByName(GsonHelper.convertToString(element, "lane"), "lanes", HighwayArrow.values(), HighwayArrow::getName));
        }
        if (json.has("lane_scale")) data.setLaneArrowScale(getScale(json, "lane_scale"));

        return new HighwaySignTemplate(id, GsonHelper.getAsString(json, "category", "other"), data);
    }

    private static HighwaySignLine parseLine(JsonObject json) {
        HighwaySignLine line = new HighwaySignLine();
        String text = GsonHelper.getAsString(json, "text", "");
        if (text.length() > HighwaySignLine.MAX_TEXT_LENGTH) {
            throw new JsonParseException("'text' is longer than " + HighwaySignLine.MAX_TEXT_LENGTH + " characters");
        }
        line.setText(text);
        if (json.has("scale")) line.setScale(getScale(json, "scale"));
        if (json.has("align")) line.setAlignment(getEnum(json, "align", TextAlignment.values(), TextAlignment::getName));
        if (json.has("arrow")) line.setArrow(getEnum(json, "arrow", HighwayArrow.values(), HighwayArrow::getName));
        if (json.has("arrow_side")) line.setArrowSide(getEnum(json, "arrow_side", ArrowSide.values(), ArrowSide::getName));
        if (json.has("text_color")) line.setTextColor(getColor(json, "text_color"));
        line.setArrowUsesLineColor(GsonHelper.getAsBoolean(json, "arrow_uses_line_color", true));
        if (json.has("highlight")) line.setHighlightColor(getColor(json, "highlight"));
        if (json.has("highlight_area")) line.setHighlightArea(getEnum(json, "highlight_area", HighlightArea.values(), HighlightArea::getName));
        line.setStickToBottom(GsonHelper.getAsBoolean(json, "stick_to_bottom", false));
        line.sanitize();
        return line;
    }

    private static int getColor(JsonObject json, String key) {
        return HighwaySymbols.parseColor(GsonHelper.getAsString(json, key));
    }

    private static float getScale(JsonObject json, String key) {
        return getInRange(json, key, HighwaySignLine.MIN_SCALE, HighwaySignLine.MAX_SCALE);
    }

    private static float getInRange(JsonObject json, String key, float min, float max) {
        float value = GsonHelper.getAsFloat(json, key);
        if (!(value >= min && value <= max)) {
            throw new JsonParseException("'" + key + "' must be between " + min + " and " + max);
        }
        return value;
    }

    private static <T> T getEnum(JsonObject json, String key, T[] values, Function<T, String> name) {
        return getByName(GsonHelper.getAsString(json, key), key, values, name);
    }

    private static <T> T getByName(String value, String key, T[] values, Function<T, String> name) {
        return Arrays.stream(values).filter(x -> name.apply(x).equals(value)).findFirst().orElseThrow(() -> new JsonParseException(
            "Unknown value '" + value + "' of '" + key + "', expected one of: " + Arrays.stream(values).map(name).collect(Collectors.joining(", "))));
    }
}
