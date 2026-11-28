package exiledsector.charts.atlas;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.impl.campaign.procgen.StarSystemGenerator.StarSystemType;
import exiledsector.ModCsv;
import exiledsector.charts.anomaly.AtlasRule;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.content.ChartFaction;
import exiledsector.charts.content.ChartFactions;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.layout.feature.ChartFeatures;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.layout.ChartLayoutGenerator;
import exiledsector.charts.layout.ChartLayoutRecipe;
import exiledsector.charts.layout.ChartLook;
import exiledsector.charts.content.ModdedChartFactions;
import exiledsector.charts.layout.ChartShape;
import exiledsector.charts.layout.abyss.AbyssPalette;
import exiledsector.charts.anomaly.ChartAnomaly;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.ui.util.ColorUtil;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import exiledsector.data.EnumKeys;
import exiledsector.compat.ChartModGates;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class AtlasData {

    static final String REGIONS_PATH = "data/config/exiledSector/atlas_regions.csv";
    static final String LAYOUTS_PATH = "data/config/exiledSector/atlas_layouts.csv";
    static final String ANOMALY_CHANCES_PATH = "data/config/exiledSector/atlas_anomaly_chances.csv";
    static final String SPECIALS_PATH = "data/config/exiledSector/atlas_specials.csv";
    static final String NODE_EFFECTS_PATH = "data/config/exiledSector/atlas_node_effects.csv";
    static final String DECORATIONS_PATH = "data/config/exiledSector/atlas_decorations.csv";
    static final String ABYSS_PALETTES_PATH = "data/config/exiledSector/atlas_abyss_palettes.csv";
    static final String ID_COLUMN = "id";
    static final String VOID_MARKER = "void";
    static final String ANOMALY_MARKER = "anomaly";
    static final String MODDED_FACTIONS = "modded_factions";
    private static final Logger LOG = Logger.getLogger(AtlasData.class);
    private static final Pattern HEX_COLOUR = Pattern.compile("#?([0-9a-fA-F]{6}|[0-9a-fA-F]{8})");
    private static final CsvTable<Layouts> LAYOUTS = new CsvTable<>(LAYOUTS_PATH, ID_COLUMN, LOG, Layouts.EMPTY, AtlasData::parseLayouts);
    private static final CsvTable<Map<String, AtlasDecoration>> DECORATIONS = new CsvTable<>(DECORATIONS_PATH, ID_COLUMN, LOG, Map.of(),
            AtlasData::parseDecorations);
    private static final CsvTable<Map<String, AbyssPalette>> ABYSS_PALETTES = new CsvTable<>(ABYSS_PALETTES_PATH, ID_COLUMN, LOG, Map.of(),
            AtlasData::parseAbyssPalettes);
    private static final CsvTable<Regions> REGIONS = new CsvTable<>(REGIONS_PATH, ID_COLUMN, LOG, Regions.EMPTY,
            (csv, rows) -> parseRegions(csv, rows, factionIds(), ModdedChartFactions.detect(factionIds())));
    private static final CsvTable<Map<String, AtlasAnomalyChance>> ANOMALY_CHANCES = new CsvTable<>(ANOMALY_CHANCES_PATH, ID_COLUMN, LOG, Map.of(),
            AtlasData::parseAnomalyChances);
    private static final CsvTable<List<AtlasSpecial>> SPECIALS = new CsvTable<>(SPECIALS_PATH, ID_COLUMN, LOG, List.of(), AtlasData::parseSpecials);
    private static final CsvTable<Map<String, List<ChartGenContext.AppliedEffect>>> NODE_EFFECTS = new CsvTable<>(NODE_EFFECTS_PATH, ID_COLUMN, LOG,
            Map.of(), AtlasData::parseNodeEffects);

    private record Layouts(Map<String, AtlasLayout> byId, Map<String, Float> weights) {

        static final Layouts EMPTY = new Layouts(Map.of(), Map.of());
    }

    private record Regions(List<AtlasRegion> regions, Map<String, ChartLook> looks, Map<String, AtlasAmbience> ambiences) {

        static final Regions EMPTY = new Regions(List.of(), Map.of(), Map.of());
    }

    private AtlasData() {
    }

    public static void load() {
        LAYOUTS.load();
        DECORATIONS.load();
        ABYSS_PALETTES.load();
        REGIONS.load();
        ANOMALY_CHANCES.load();
        SPECIALS.load();
        NODE_EFFECTS.load();
        AtlasRuntime.invalidate();
        LOG.info("[ExiledSector] The atlas has " + REGIONS.get().regions().size() + " region(s), " + LAYOUTS.get().weights().size() + " layout(s) and "
                + SPECIALS.get().size() + " special site(s)");
    }

    public static AtlasRules rules() {
        Map<String, Float> factionWeights = new LinkedHashMap<>();
        for (ChartFaction faction : ChartFactions.all()) {
            factionWeights.put(faction.factionId(), faction.weight());
        }
        Map<String, AtlasAnomalyChance> rules = ANOMALY_CHANCES.get();
        AtlasAnomalyChance sharedChance = rule(rules, ANOMALY_MARKER);
        List<AtlasAnomalyCandidate> anomalies = new ArrayList<>();
        for (ChartAnomalies.Definition definition : ChartAnomalies.definitions()) {
            ChartAnomaly anomaly = ChartAnomalies.byId(definition.id());
            if (anomaly != null) {
                AtlasRule rule = AtlasRule.of(anomaly);
                anomalies.add(new AtlasAnomalyCandidate(definition.id(), definition.weight(), definition.requiredMod(), definition.replacesStar(),
                        definition.excludes(), (traits, weight) -> rule.fitsAt(traits) ? rule.atlasWeight(traits, weight) : 0f,
                        rules.get(definition.id()), definition.biomes()));
            }
        }
        return new AtlasRules(REGIONS.get().regions(), LAYOUTS.get().weights(), factionWeights, rule(rules, VOID_MARKER), sharedChance, SPECIALS.get(),
                anomalies);
    }

    public static Color regionTint(String regionId) {
        ChartLook look = regionId == null ? null : REGIONS.get().looks().get(regionId);
        return look == null ? null : look.lightTint();
    }

    public static AtlasAmbience ambience(String regionId) {
        AtlasAmbience ambience = regionId == null ? null : REGIONS.get().ambiences().get(regionId);
        return ambience == null ? AtlasAmbience.BARE : ambience;
    }

    public static AtlasDecoration decoration(String decorationId) {
        return DECORATIONS.get().get(decorationId);
    }

    public static boolean knowsRegion(String regionId) {
        return REGIONS.get().looks().containsKey(regionId);
    }

    public static boolean regionOpen(String regionId, AtlasUnlocks unlocks) {
        return REGIONS.get().regions().stream().anyMatch(region -> region.id().equals(regionId) && region.availableWith(unlocks));
    }

    public static boolean knowsLayout(String layoutId) {
        return LAYOUTS.get().byId().containsKey(layoutId);
    }

    public static ChartLayoutRecipe recipeFor(String regionId, String layoutId) {
        ChartLook look = regionId == null ? ChartLook.PLAIN : REGIONS.get().looks().getOrDefault(regionId, ChartLook.PLAIN);
        AtlasLayout layout = layoutId == null ? null : LAYOUTS.get().byId().get(layoutId);
        return new ChartLayoutRecipe(look, layout == null ? ChartShape.ANY : layout.shape());
    }

    public static AtlasUnlocks unlocksFor(SectorAPI sector) {
        Set<String> keys = new HashSet<>();
        REGIONS.get().regions().forEach(region -> keys.add(region.unlock()));
        SPECIALS.get().forEach(special -> keys.add(special.unlock()));
        keys.remove("");
        Set<String> unlocked = new HashSet<>();
        if (sector != null) {
            for (String key : keys) {
                if (sector.getPlayerMemoryWithoutUpdate().getBoolean(key)) {
                    unlocked.add(key);
                }
            }
        }
        return new AtlasUnlocks(ChartModGates::met, unlocked);
    }

    private static AtlasAnomalyChance rule(Map<String, AtlasAnomalyChance> rules, String id) {
        return rules.getOrDefault(id, AtlasAnomalyChance.NEVER);
    }

    static Set<String> factionIds() {
        Set<String> ids = new HashSet<>();
        ChartFactions.all().forEach(faction -> ids.add(faction.factionId()));
        return ids;
    }

    static List<String> registerLayouts(JSONArray rows) throws JSONException {
        return LAYOUTS.register(rows);
    }

    private static Layouts parseLayouts(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, AtlasLayout> loaded = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            int minOrbits = csv.integer(row, "min_orbits", -1, id);
            int maxOrbits = csv.integer(row, "max_orbits", minOrbits, id);
            if (minOrbits < 0 && maxOrbits >= 0) {
                minOrbits = maxOrbits;
            }
            if (minOrbits >= 0 && maxOrbits < minOrbits) {
                csv.problem(id, "max_orbits", maxOrbits + " (below min_orbits)");
            }
            String feature = ModCsv.text(row, "feature");
            if (!feature.isEmpty() && ChartFeatures.byId(feature) == null) {
                csv.problem(id, "feature", feature + " (no feature class, or no row in atlas_features.csv)");
                feature = "";
            }
            loaded.put(id, new AtlasLayout(id, csv.number(row, "weight", 1f, id), new ChartShape(systemTypes(csv, row, id), minOrbits, maxOrbits,
                    csv.number(row, "max_orbit_radius", Float.NaN, id), categoryWeights(csv, row, "terrain", id), feature)));
        });
        Map<String, Float> weights = new LinkedHashMap<>();
        loaded.forEach((id, layout) -> weights.put(id, layout.weight()));
        return new Layouts(Map.copyOf(loaded), Map.copyOf(weights));
    }

    private static Map<StarSystemType, Float> systemTypes(CsvRows csv, JSONObject row, String rowId) {
        Map<StarSystemType, Float> types = new EnumMap<>(StarSystemType.class);
        csv.weights(row, "system_types", rowId, null).forEach((name, weight) -> {
            StarSystemType type = ChartLayoutGenerator.parseRecipeType(name);
            if (type == null) {
                csv.problem(rowId, "system_types", name + " (not a chart system type)");
            } else {
                types.put(type, weight);
            }
        });
        return types;
    }

    private static Map<String, Float> categoryWeights(CsvRows csv, JSONObject row, String column, String rowId) {
        Map<String, Float> categories = csv.weights(row, column, rowId, null);
        for (String category : List.copyOf(categories.keySet())) {
            if (ChartLayoutRecipe.ANOMALY_CATEGORIES.contains(category)) {
                csv.problem(rowId, column, category + " (only anomalies add it)");
                categories.remove(category);
            }
        }
        return categories;
    }

    private static ChartLook look(CsvRows csv, JSONObject row, String rowId) {
        Map<String, Float> stars = csv.weights(row, "stars", rowId, null);
        for (String star : List.copyOf(stars.keySet())) {
            if (ChartLayoutRecipe.isAnomalyStar(star)) {
                csv.problem(rowId, "stars", star + " (only anomalies add it)");
                stars.remove(star);
            }
        }
        float nebulaChance = Math.max(0f, Math.min(1f, csv.fraction(row, "nebula_chance", Float.NaN, rowId)));
        return new ChartLook(CsvRows.entries(ModCsv.text(row, "backgrounds")), CsvRows.entries(ModCsv.text(row, "nebula_backgrounds")),
                nebulaChance, colour(csv, row, "light_tint", rowId), csv.number(row, "light_tint_strength", 0f, rowId), stars,
                categoryWeights(csv, row, "planets", rowId), csv.flag(row, "keep_ruins", false, rowId), ModCsv.text(row, "music"),
                paletteWeights(csv, row, rowId));
    }

    private static Map<AbyssPalette, Float> paletteWeights(CsvRows csv, JSONObject row, String rowId) {
        Map<String, AbyssPalette> known = ABYSS_PALETTES.get();
        Map<AbyssPalette, Float> weights = new LinkedHashMap<>();
        csv.weights(row, "abyss_palettes", rowId, known.keySet()).forEach((id, weight) -> weights.put(known.get(id), weight));
        return weights;
    }

    static List<String> registerAbyssPalettes(JSONArray rows) throws JSONException {
        return ABYSS_PALETTES.register(rows);
    }

    private static Map<String, AbyssPalette> parseAbyssPalettes(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, AbyssPalette> loaded = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            Color colour = colour(csv, row, "colour", id);
            Color darkColour = colour(csv, row, "dark_colour", id);
            if (colour == null || darkColour == null) {
                csv.skipRow(id, "needs a colour and a dark_colour");
                return;
            }
            loaded.put(id, new AbyssPalette(id, colour, darkColour, csv.fraction(row, "vignette", 1f, id)));
        });
        return Map.copyOf(loaded);
    }

    private static Color colour(CsvRows csv, JSONObject row, String column, String rowId) {
        String text = ModCsv.text(row, column);
        Color colour = HEX_COLOUR.matcher(text).matches() ? ColorUtil.parseHexColorOrNull(text) : null;
        if (colour == null && !text.isEmpty()) {
            csv.problem(rowId, column, text);
        }
        return colour;
    }

    static List<String> registerRegions(JSONArray rows, Set<String> knownFactions) throws JSONException {
        return registerRegions(rows, knownFactions, List.of());
    }

    static List<String> registerRegions(JSONArray rows, Set<String> knownFactions, List<String> moddedFactions) throws JSONException {
        return REGIONS.register(rows, (csv, tableRows) -> parseRegions(csv, tableRows, knownFactions, moddedFactions));
    }

    private static Regions parseRegions(CsvRows csv, JSONArray rows, Set<String> knownFactions, List<String> moddedFactions) throws JSONException {
        Map<String, AtlasRegion> loaded = new LinkedHashMap<>();
        Map<String, ChartLook> loadedLooks = new LinkedHashMap<>();
        Map<String, AtlasAmbience> loadedAmbiences = new LinkedHashMap<>();
        Set<String> layoutIds = LAYOUTS.get().weights().keySet();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            float size = csv.number(row, "size", 1f, id);
            if (size < AtlasRegion.MIN_SIZE || size > AtlasRegion.MAX_SIZE) {
                csv.problem(id, "size", size + " (needs " + AtlasRegion.MIN_SIZE + " to " + AtlasRegion.MAX_SIZE + ")");
            }
            float density = csv.fraction(row, "density", 1f, id);
            loaded.put(id, new AtlasRegion(id, csv.number(row, "weight", 1f, id), csv.integer(row, "min_steps", 0, id),
                    ModCsv.text(row, "requires_mod"), ModCsv.text(row, "unlock"), csv.weights(row, "layouts", id, layoutIds),
                    factionWeights(csv, row, id, knownFactions, moddedFactions),
                    csv.weights(row, "anomaly_weights", id, null),
                    csv.integer(row, "max_steps", AtlasRegion.NO_MAX_STEPS, id), csv.number(row, "weight_per_step", 0f, id), size, density,
                    csv.weights(row, "neighbours", id, null), csv.fraction(row, "clouds", 0f, id), csv.fraction(row, "walls", 0f, id)));
            loadedLooks.put(id, look(csv, row, id));
            loadedAmbiences.put(id, ambience(csv, row, id));
        });
        for (AtlasRegion region : loaded.values()) {
            for (String neighbour : region.neighbourWeights().keySet()) {
                if (!loaded.containsKey(neighbour)) {
                    csv.problem(region.id(), "neighbours", neighbour + " (no region has this id)");
                }
            }
        }
        AtlasRegion normal = loaded.get(AtlasRegion.NORMAL);
        if (normal == null) {
            csv.problem(AtlasRegion.NORMAL, ID_COLUMN, "missing (normal space uses no layouts, factions or leanings)");
        } else if (!normal.requiredMod().isEmpty() || !normal.unlock().isEmpty() || normal.minSteps() > 0) {
            csv.problem(AtlasRegion.NORMAL, "requires_mod/unlock/min_steps", "set (normal space is always open, so these are ignored)");
            loaded.put(AtlasRegion.NORMAL, new AtlasRegion(AtlasRegion.NORMAL, normal.weight(), 0, "", "", normal.layoutWeights(),
                    normal.factionWeights(), normal.anomalyWeights(), normal.maxSteps(), normal.weightPerStep(), normal.size(), normal.density(),
                    normal.neighbourWeights(), normal.clouds(), normal.walls()));
        }
        return new Regions(List.copyOf(loaded.values()), Map.copyOf(loadedLooks), Map.copyOf(loadedAmbiences));
    }

    private static Map<String, Float> factionWeights(CsvRows csv, JSONObject row, String rowId, Set<String> knownFactions,
                                                     List<String> moddedFactions) {
        Set<String> known = null;
        if (ModCsv.text(row, "requires_mod").isEmpty()) {
            known = new HashSet<>(knownFactions);
            known.add(MODDED_FACTIONS);
        }
        Map<String, Float> weights = csv.weights(row, "factions", rowId, known);
        Float moddedWeight = weights.remove(MODDED_FACTIONS);
        if (moddedWeight != null) {
            moddedFactions.forEach(factionId -> weights.putIfAbsent(factionId, moddedWeight));
        }
        return weights;
    }

    private static AtlasAmbience ambience(CsvRows csv, JSONObject row, String rowId) {
        float storms = csv.fraction(row, "hyperspace_storms", 0f, rowId);
        Map<String, Float> picks = csv.weights(row, "decorations", rowId, DECORATIONS.get().keySet());
        return new AtlasAmbience(storms, colour(csv, row, "cloud_colour", rowId), picks,
                csv.number(row, "decoration_density", picks.isEmpty() ? 0f : 1f, rowId), csv.flag(row, "abyss", false, rowId));
    }

    static List<String> registerDecorations(JSONArray rows) throws JSONException {
        return DECORATIONS.register(rows);
    }

    private static Map<String, AtlasDecoration> parseDecorations(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, AtlasDecoration> loaded = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            List<String> sprites = CsvRows.entries(ModCsv.text(row, "sprite"));
            if (sprites.isEmpty()) {
                csv.skipRow(id, "needs at least one sprite");
                return;
            }
            loaded.put(id, new AtlasDecoration(id, sprites, ModCsv.text(row, "glow"), csv.integer(row, "columns", 1, id), csv.integer(row, "rows", 1, id),
                    csv.number(row, "size", 0.05f, id), csv.fraction(row, "size_jitter", 0f, id), csv.integer(row, "count", 1, id),
                    csv.number(row, "spread", 0f, id), csv.number(row, "spin", 0f, id), csv.number(row, "drift", 0f, id), colour(csv, row, "colour", id),
                    colour(csv, row, "glow_colour", id), csv.number(row, "alpha", 1f, id), csv.number(row, "pulse", 0f, id),
                    csv.number(row, "ping", 0f, id), CsvRows.entries(ModCsv.text(row, "scatter"))));
        });
        loaded.replaceAll((id, decoration) -> knownScatter(csv, decoration, loaded.keySet()));
        return Map.copyOf(loaded);
    }

    private static AtlasDecoration knownScatter(CsvRows csv, AtlasDecoration decoration, Set<String> knownIds) {
        List<String> known = new ArrayList<>();
        for (String scatterId : decoration.scatter()) {
            if (knownIds.contains(scatterId) && !scatterId.equals(decoration.id())) {
                known.add(scatterId);
            } else {
                csv.problem(decoration.id(), "scatter", scatterId + " (needs another decoration id)");
            }
        }
        return known.size() == decoration.scatter().size() ? decoration
                : new AtlasDecoration(decoration.id(), decoration.sprites(), decoration.glow(), decoration.columns(), decoration.rows(), decoration.size(),
                decoration.sizeJitter(), decoration.count(), decoration.spread(), decoration.spin(), decoration.drift(), decoration.colour(),
                decoration.glowColour(), decoration.alpha(), decoration.pulse(), decoration.ping(), known);
    }

    static List<String> registerAnomalyChances(JSONArray rows) throws JSONException {
        return ANOMALY_CHANCES.register(rows);
    }

    private static Map<String, AtlasAnomalyChance> parseAnomalyChances(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, AtlasAnomalyChance> loaded = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            if (!List.of(VOID_MARKER, ANOMALY_MARKER).contains(id) && ChartAnomalies.byId(id) == null) {
                csv.skipRow(id, "no atlas marker or anomaly has this id");
                return;
            }
            float chance = csv.number(row, "chance", 0f, id);
            loaded.put(id, new AtlasAnomalyChance(chance, csv.number(row, "chance_per_step", 0f, id), csv.number(row, "max_chance", 1f, id)));
        });
        return Map.copyOf(loaded);
    }

    static List<String> registerSpecials(JSONArray rows) throws JSONException {
        return SPECIALS.register(rows);
    }

    private static List<AtlasSpecial> parseSpecials(CsvRows csv, JSONArray rows) throws JSONException {
        List<AtlasSpecial> loaded = new ArrayList<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            String placementText = ModCsv.text(row, "placement");
            AtlasSpecial.Placement placement = placementText.isEmpty() ? AtlasSpecial.Placement.CHUNK
                    : EnumKeys.parse(AtlasSpecial.Placement.class, placementText);
            if (placement == null) {
                csv.skipRow(id, "placement must be chunk or fixed");
                return;
            }
            AtlasSpecial.Kind kind = AtlasSpecial.Kind.parse(ModCsv.text(row, "kind"));
            if (kind == null) {
                csv.skipRow(id, "kind must be infestation, sensor_array, bastion or unique");
                return;
            }
            float radius = csv.number(row, "radius", 0f, id);
            if (radius > AtlasSpecial.MOST_RADIUS) {
                csv.problem(id, "radius", radius + " (at most " + AtlasSpecial.MOST_RADIUS + ")");
            }
            loaded.add(new AtlasSpecial(id, kind, placement, csv.number(row, "chance", 0f, id), csv.number(row, "min_steps", 1f, id),
                    radius, csv.integer(row, "count", 1, id), csv.number(row, "steps", 1f, id), ModCsv.text(row, "requires_mod"),
                    ModCsv.text(row, "unlock"), ModCsv.text(row, "faction")));
        });
        return List.copyOf(loaded);
    }

    public static List<ChartGenContext.AppliedEffect> nodeEffects(String id) {
        return NODE_EFFECTS.get().getOrDefault(id, List.of());
    }

    public static List<String> registerNodeEffects(JSONArray rows) throws JSONException {
        return NODE_EFFECTS.register(rows);
    }

    private static Map<String, List<ChartGenContext.AppliedEffect>> parseNodeEffects(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, List<ChartGenContext.AppliedEffect>> loaded = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            List<ChartGenContext.AppliedEffect> effects = new ArrayList<>();
            csv.weights(row, "effects", id, null, true).forEach((name, value) -> {
                ChartModifier effect = ChartModifier.byNameOrNull(name);
                if (effect == null) {
                    csv.problem(id, "effects", name + " (not a chart effect)");
                } else {
                    effects.add(new ChartGenContext.AppliedEffect(effect, value));
                }
            });
            loaded.put(id, List.copyOf(effects));
        });
        return Map.copyOf(loaded);
    }

    static void resetForTests() {
        NODE_EFFECTS.clear();
        LAYOUTS.clear();
        REGIONS.clear();
        DECORATIONS.clear();
        ABYSS_PALETTES.clear();
        ANOMALY_CHANCES.clear();
        SPECIALS.clear();
    }
}
