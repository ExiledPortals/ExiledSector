package exiledsector.charts.atlas;

import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.impl.campaign.procgen.StarSystemGenerator.StarSystemType;
import exiledsector.charts.layout.ChartLayoutRecipe;
import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.MagneticStorm;
import exiledsector.charts.content.ChartFactions;
import exiledsector.charts.layout.abyss.AbyssPalette;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AtlasDataTest {

    private static final String MOD_FACTIONS_FOLDER = "data/config/exerelinFactionConfig/";

    private static Map<String, Integer> load(Map<String, JSONArray> served) throws Exception {
        return TestAtlasData.load(served);
    }

    private static void useFactions(String... factionIds) throws Exception {
        JSONArray rows = new JSONArray();
        for (String factionId : factionIds) {
            rows.put(new JSONObject().put("faction", factionId));
        }
        ChartFactions.register(rows);
    }

    @Test
    void theShippedAtlasTablesParseWithoutProblems() throws Exception {
        ChartTables.loadShipped();
        ChartTables.loadFeatures();
        ChartTables.loadAnomalies();

        Map<String, Integer> problems = TestAtlasData.loadShipped();

        for (String path : List.of(AtlasData.LAYOUTS_PATH, AtlasData.DECORATIONS_PATH, AtlasData.ABYSS_PALETTES_PATH, AtlasData.REGIONS_PATH,
                AtlasData.ANOMALY_CHANCES_PATH, AtlasData.SPECIALS_PATH)) {
            assertEquals(0, problems.getOrDefault(path, 0), path);
        }
        AtlasRules rules = AtlasData.rules();

        assertFalse(rules.regions().isEmpty());
        assertTrue(rules.anomalies().stream().allMatch(candidate -> candidate.ownChance() == null));
        for (AtlasRegion region : rules.regions()) {
            for (String decorationId : AtlasData.ambience(region.id()).decorations().keySet()) {
                AtlasDecoration decoration = AtlasData.decoration(decorationId);
                assertTrue(decoration.sprites().stream().allMatch(path -> path.startsWith("graphics/")), decorationId);
            }
        }
        assertTrue(AtlasData.rules().region("storm_belt").walls() > 0.5f);
        assertEquals(Set.of("derelict"), AtlasData.rules().region("derelict_graveyard").factionWeights().keySet());
        assertEquals(Set.of("remnant"), AtlasData.rules().region("remnant_expanse").factionWeights().keySet());
        Set<String> normalFactions = AtlasData.rules().normalRegion().factionWeights().keySet();
        assertTrue(normalFactions.contains("hegemony"), normalFactions.toString());
        assertFalse(normalFactions.contains("derelict") || normalFactions.contains("remnant") || normalFactions.contains("rat_abyssals"));
        assertFalse(normalFactions.contains(AtlasData.MODDED_FACTIONS));
        assertTrue(AtlasData.ambience(AtlasRegion.NORMAL).decorations().isEmpty());
        assertFalse(AtlasData.ambience(AtlasRegion.NORMAL).abyss());
        assertEquals(Set.of("threat"), AtlasData.rules().region("threat_expanse").factionWeights().keySet());
        assertTrue(AtlasData.ambience("threat_expanse").abyss());
        assertFalse(normalFactions.contains("threat"));
        assertEquals(Set.of("dweller"), AtlasData.rules().region("umbral_deep").factionWeights().keySet());
        assertEquals("$encounteredDweller", AtlasData.rules().region("umbral_deep").unlock());
        assertTrue(AtlasData.ambience("umbral_deep").abyss());
        assertEquals(Map.of(StarSystemType.DEEP_SPACE, 1f), AtlasData.recipeFor("umbral_deep", "abyssal_void").shape().systemTypeWeights());
        assertFalse(normalFactions.contains("dweller"));
        assertEquals(Map.of(StarSystemType.DEEP_SPACE, 1f), AtlasData.recipeFor("threat_expanse", "abyssal_void").shape().systemTypeWeights());
        assertEquals(0f, AtlasData.rules().layoutWeights().get("abyssal_void"));
        assertEquals(0f, AtlasData.rules().layoutWeights().get("abyssal_depths"));
        assertEquals(4, AtlasData.recipeFor("abyssal_rift", "abyssal_depths").look().abyssPalettes().size());
        assertEquals(0, AtlasData.recipeFor("abyssal_rift", "abyssal_depths").shape().maxOrbits());
        assertEquals(0f, AtlasData.rules().region("abyssal_rift").anomalyWeight(MagneticStorm.ANOMALY_ID));
        assertFalse(AtlasData.recipeFor("threat_expanse", "abyssal_void").look().abyssal());
        assertEquals(3, rules.specials().stream().filter(special -> special.placement() == AtlasSpecial.Placement.FIXED)
                .mapToInt(AtlasSpecial::count).sum());
    }

    @Test
    void weightListsReadIdsWithOptionalWeightsAndRejectUnknownOrBrokenEntries() throws Exception {
        useFactions("pirates", "remnant");
        JSONArray layouts = new JSONArray().put(new JSONObject().put("id", "compact")).put(new JSONObject().put("id", "sprawling"));
        JSONArray rows = new JSONArray().put(new JSONObject().put("id", AtlasRegion.NORMAL)).put(new JSONObject().put("id", "reach").put("layouts", "compact:2; sprawling; missing:1")
                .put("factions", "pirates:x; remnant:3").put("anomaly_weights", "black_hole:4"));

        Map<String, Integer> problems = load(Map.of(AtlasData.LAYOUTS_PATH, layouts, AtlasData.REGIONS_PATH, rows));
        AtlasRegion reach = AtlasData.rules().region("reach");

        assertEquals(Map.of("compact", 2f, "sprawling", 1f), reach.layoutWeights());
        assertEquals(Map.of("remnant", 3f), reach.factionWeights());
        assertEquals(4f, reach.anomalyWeight("black_hole"));
        assertEquals(1f, reach.anomalyWeight("flares"));
        assertEquals(2, problems.get(AtlasData.REGIONS_PATH));
    }

    @Test
    void theAnyAnomalyEntryWeighsEveryAnomalyTheRegionDoesNotList() throws Exception {
        JSONArray rows = new JSONArray().put(new JSONObject().put("id", AtlasRegion.NORMAL))
                .put(new JSONObject().put("id", "rift").put("anomaly_weights", "*:0; black_hole:2"));

        assertEquals(0, load(Map.of(AtlasData.REGIONS_PATH, rows)).getOrDefault(AtlasData.REGIONS_PATH, 0));
        AtlasRegion rift = AtlasData.rules().region("rift");

        assertEquals(2f, rift.anomalyWeight("black_hole"));
        assertEquals(0f, rift.anomalyWeight("flares"));
    }

    @Test
    void theModdedFactionsEntryAddsEachDetectedFactionAtItsWeight() throws Exception {
        useFactions("pirates");
        JSONArray rows = new JSONArray().put(new JSONObject().put("id", AtlasRegion.NORMAL).put("factions", "pirates:10; modded_factions:4"));

        Map<String, Integer> problems = TestAtlasData.load(Map.of(AtlasData.REGIONS_PATH, rows), settings -> {
            JSONArray modFactions = new JSONArray();
            for (String factionId : List.of("kesteven", "pirates", "roider")) {
                modFactions.put(new JSONObject().put("faction", factionId));
                when(settings.getFactionSpec(factionId)).thenReturn(mock(FactionSpecAPI.class));
                when(settings.getMergedJSON(MOD_FACTIONS_FOLDER + factionId + ".json")).thenReturn(new JSONObject());
            }
            when(settings.getMergedSpreadsheetData("faction", MOD_FACTIONS_FOLDER + "mod_factions.csv")).thenReturn(modFactions);
        });

        assertEquals(0, problems.getOrDefault(AtlasData.REGIONS_PATH, 0));
        assertEquals(Map.of("pirates", 10f, "kesteven", 4f, "roider", 4f), AtlasData.rules().normalRegion().factionWeights());

        load(Map.of(AtlasData.REGIONS_PATH, rows));

        assertEquals(Map.of("pirates", 10f), AtlasData.rules().normalRegion().factionWeights());
    }

    @Test
    void aRegionLookAndALayoutCombineIntoOneRecipe() throws Exception {
        ChartTables.loadFeatures();
        JSONArray layouts = new JSONArray()
                .put(new JSONObject().put("id", "ringed").put("system_types", "SINGLE:3; BINARY_FAR:1; NEBULA:2").put("min_orbits", "4")
                        .put("max_orbits", "6").put("max_orbit_radius", "12000").put("terrain", "cat_terrain_rings:2; cat_magfield:5")
                        .put("feature", "ringed_giant"));
        JSONArray regions = new JSONArray()
                .put(new JSONObject().put("id", AtlasRegion.NORMAL))
                .put(new JSONObject().put("id", "frozen").put("backgrounds", "a.jpg; b.jpg").put("nebula_chance", "0.3")
                        .put("light_tint", "#A0C8FF").put("light_tint_strength", "0.25").put("stars", "star_red_dwarf:2; black_hole:4")
                        .put("planets", "cat_frozen:4; cat_terrain_rings:3").put("keep_ruins", "yes"));

        Map<String, Integer> problems = load(Map.of(AtlasData.LAYOUTS_PATH, layouts, AtlasData.REGIONS_PATH, regions));
        ChartLayoutRecipe recipe = AtlasData.recipeFor("frozen", "ringed");
        ChartLayoutRecipe plain = AtlasData.recipeFor(AtlasRegion.NORMAL, "missing");

        assertEquals(2, problems.get(AtlasData.LAYOUTS_PATH));
        assertEquals(1, problems.get(AtlasData.REGIONS_PATH));
        assertEquals(Map.of(StarSystemType.SINGLE, 3f, StarSystemType.BINARY_FAR, 1f), recipe.shape().systemTypeWeights());
        assertEquals(4, recipe.shape().minOrbits());
        assertEquals(6, recipe.shape().maxOrbits());
        assertEquals(12000f, recipe.shape().orbitRadiusLimit());
        assertEquals("ringed_giant", recipe.shape().featureId());
        assertEquals(List.of("a.jpg", "b.jpg"), recipe.look().backgrounds());
        assertEquals(0.3f, recipe.look().nebulaChance());
        assertEquals(new Color(0xA0, 0xC8, 0xFF), recipe.look().lightTint());
        assertEquals(Map.of("star_red_dwarf", 2f), recipe.look().starWeights());
        assertEquals(4f, recipe.categoryWeight("cat_frozen", 1f));
        assertEquals(6f, recipe.categoryWeight("cat_terrain_rings", 1f));
        assertTrue(recipe.look().keepRuins());
        assertFalse(plain.shape().setsOrbits());
        assertTrue(plain.shape().systemTypeWeights().isEmpty());
    }

    @Test
    void abyssPalettesResolveInListedOrderAndBadRowsAreReported() throws Exception {
        JSONArray palettesRows = new JSONArray()
                .put(new JSONObject().put("id", "red").put("colour", "#FF0032").put("dark_colour", "#4D000F"))
                .put(new JSONObject().put("id", "amber").put("colour", "#FF7B00").put("dark_colour", "#4D2500").put("vignette", "0.5"))
                .put(new JSONObject().put("id", "broken").put("colour", "#FF7B00"));
        JSONArray regions = new JSONArray()
                .put(new JSONObject().put("id", AtlasRegion.NORMAL))
                .put(new JSONObject().put("id", "rift").put("abyss_palettes", "amber:2; red; broken:1"));

        Map<String, Integer> problems = load(Map.of(AtlasData.ABYSS_PALETTES_PATH, palettesRows, AtlasData.REGIONS_PATH, regions));
        Map<AbyssPalette, Float> palettes = AtlasData.recipeFor("rift", null).look().abyssPalettes();

        assertEquals(1, problems.get(AtlasData.ABYSS_PALETTES_PATH));
        assertEquals(1, problems.get(AtlasData.REGIONS_PATH));
        assertEquals(List.of(new Color(0xFF, 0x7B, 0x00), new Color(0xFF, 0x00, 0x32)), palettes.keySet().stream().map(AbyssPalette::colour).toList());
        assertEquals(List.of(2f, 1f), List.copyOf(palettes.values()));
        AbyssPalette amber = palettes.keySet().iterator().next();
        assertEquals(new Color(0x4D, 0x25, 0x00), amber.darkColour());
        assertEquals(0.5f, amber.vignette());
        assertEquals(1f, List.copyOf(palettes.keySet()).get(1).vignette());
        assertFalse(AtlasData.recipeFor(AtlasRegion.NORMAL, null).look().abyssal());
    }

    @Test
    void normalSpaceMustBeListedAndIsAlwaysOpen() throws Exception {
        Map<String, Integer> missing = load(Map.of(AtlasData.REGIONS_PATH, new JSONArray().put(new JSONObject().put("id", "furnace"))));

        assertEquals(1, missing.get(AtlasData.REGIONS_PATH));
        assertEquals(AtlasRegion.DEFAULT_NORMAL, AtlasData.rules().normalRegion());

        Map<String, Integer> gated = load(Map.of(AtlasData.REGIONS_PATH, new JSONArray()
                .put(new JSONObject().put("id", AtlasRegion.NORMAL).put("unlock", "$flag").put("weight", "12"))
                .put(new JSONObject().put("id", "furnace"))));
        AtlasRules rules = AtlasData.rules();

        assertEquals(1, gated.get(AtlasData.REGIONS_PATH));
        assertEquals("", rules.normalRegion().unlock());
        assertEquals(12f, rules.normalRegion().weight());
    }

    @Test
    void unknownMarkersAndBadSpecialsAreReported() throws Exception {
        JSONArray chances = new JSONArray().put(new JSONObject().put("id", "storm").put("chance", "0.1"))
                .put(new JSONObject().put("id", "magnetic_storm").put("chance", "0.2"));
        JSONArray specials = new JSONArray()
                .put(new JSONObject().put("id", "bastion").put("placement", "fixed").put("count", "4").put("steps", "25"))
                .put(new JSONObject().put("id", "nexus").put("kind", "infestation").put("radius", "12"))
                .put(new JSONObject().put("id", "odd").put("placement", "orbit"));

        Map<String, Integer> problems = load(Map.of(AtlasData.ANOMALY_CHANCES_PATH, chances, AtlasData.SPECIALS_PATH, specials));
        AtlasRules rules = AtlasData.rules();

        assertEquals(1, problems.get(AtlasData.ANOMALY_CHANCES_PATH));
        assertEquals(2, problems.get(AtlasData.SPECIALS_PATH));
        assertEquals(2, rules.specials().size());
        assertEquals(4, rules.specials().get(0).count());
        assertEquals(AtlasSpecial.MOST_RADIUS, rules.specials().get(1).radius());
    }
}
