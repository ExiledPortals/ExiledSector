package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.ChartAnomaly;
import exiledsector.charts.anomaly.DenseNebula;
import exiledsector.charts.anomaly.magneticstorm.MagneticStorm;
import exiledsector.charts.anomaly.StarAnomalies;
import exiledsector.charts.anomaly.StarRule;
import exiledsector.charts.anomaly.stellarflares.StellarFlares;
import exiledsector.charts.anomaly.abyssstorm.AbyssalStorm;
import exiledsector.charts.anomaly.breach.SpatialBreach;
import exiledsector.charts.anomaly.facility.PreCollapseFacility;
import exiledsector.charts.anomaly.forge.AbyssalResearchComplex;
import exiledsector.charts.anomaly.hypershunt.CoronalHypershunt;
import exiledsector.charts.anomaly.landmark.DomainMothership;
import exiledsector.charts.anomaly.landmark.RemnantNexusStation;
import exiledsector.charts.anomaly.shipyard.AbyssalShipyard;
import exiledsector.charts.atlas.AtlasCatalysts;
import exiledsector.compat.VaultsOfKnowledgeCompat;
import exiledsector.items.RetiredItems;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChartAnomalyDataTest {

    private static final String SPECIAL_ITEMS_PATH = "data/campaign/special_items.csv";
    private static final String CATALYST_PLUGIN_SUFFIX = ".AtlasCatalystItemPlugin";
    private static final String FACILITY_SURVEY = "exiledSector_facility_survey";
    private static final String HYPERSHUNT_SURVEY = "exiledSector_hypershunt_survey";
    private static final String SHATTERED_TERMINUS = "exiledSector_shattered_terminus";
    private static final String ABYSSAL_RIFT = "abyssal_rift";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void loadAnomalies() throws Exception {
        ChartTables.loadAnomalies();
    }

    private static Set<String> idsIn(String path) throws Exception {
        Set<String> ids = new HashSet<>();
        JSONArray rows = ProjectFiles.csvRows(path);
        for (int index = 0; index < rows.length(); index++) {
            ids.add(rows.getJSONObject(index).optString("id"));
        }
        return ids;
    }

    private static void check(List<String> violations, String anomalyId, String role, Predicate<ChartAnomalies.Definition> rule) {
        ChartAnomalies.Definition definition = ChartAnomalies.definition(anomalyId);
        if (definition == null || !rule.test(definition)) {
            violations.add(anomalyId + " should be " + role);
        }
    }

    private static Predicate<ChartAnomalies.Definition> landmarkOf(String biome) {
        return definition -> definition.biomes().equals(Set.of(biome)) && !definition.insertable() && !definition.icon().isEmpty();
    }

    private static Predicate<ChartAnomalies.Definition> biomeStationOf(String biome) {
        return definition -> definition.biomes().equals(Set.of(biome)) && !definition.insertable() && definition.perBiome() && definition.keptWhenSpent()
                && !definition.icon().isEmpty();
    }

    @Test
    void theAnomalyTableLoadsWithoutProblems() throws Exception {
        assertEquals(List.of(), ChartAnomalies.register(ProjectFiles.csvRows(ChartAnomalies.PATH)));
    }

    @Test
    void everyBuiltInAnomalyHasARowThatReplacesTheStarExactlyWhenItIsAStarAnomaly() {
        List<String> violations = new ArrayList<>();
        for (ChartAnomaly anomaly : ChartAnomalies.all()) {
            ChartAnomalies.Definition definition = ChartAnomalies.definition(anomaly.id());
            if (definition == null) {
                violations.add(anomaly.id() + " has no row");
            } else if (definition.replacesStar() != anomaly instanceof StarRule) {
                violations.add(anomaly.id() + (definition.replacesStar() ? " replaces the star but is no star anomaly" : " is a star anomaly that keeps the star"));
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyAnomalyRowKeepsItsDesignedRole() {
        float blackHoleWeight = ChartAnomalies.definition(StarAnomalies.BLACK_HOLE.id()).weight();
        List<String> violations = new ArrayList<>();
        check(violations, SpatialBreach.ANOMALY_ID, "insertable", ChartAnomalies.Definition::insertable);
        check(violations, StarAnomalies.BLACK_HOLE.id(), "never insertable", definition -> !definition.insertable());
        check(violations, MagneticStorm.ANOMALY_ID, "a storm with one loot line", definition -> definition.effects().size() == 1);
        check(violations, DenseNebula.ANOMALY_ID, "a nebula without lines", definition -> definition.effects().isEmpty());
        check(violations, StellarFlares.ANOMALY_ID, "flares without lines", definition -> definition.effects().isEmpty());
        check(violations, AbyssalStorm.ANOMALY_ID, "an insertable storm with lines that no biome places",
                definition -> definition.insertable() && definition.biomes().isEmpty() && !definition.effects().isEmpty());
        check(violations, AbyssalResearchComplex.ANOMALY_ID, "an abyssal rift landmark", landmarkOf(ABYSSAL_RIFT));
        check(violations, AbyssalShipyard.ANOMALY_ID, "an abyssal rift landmark", landmarkOf(ABYSSAL_RIFT));
        check(violations, CoronalHypershunt.ANOMALY_ID, "a rare star anomaly no ordinary catalyst inserts",
                definition -> definition.replacesStar() && !definition.insertable() && definition.weight() < blackHoleWeight && !definition.icon().isEmpty()
                        && ChartAnomalies.conflicts(CoronalHypershunt.ANOMALY_ID, StarAnomalies.BLACK_HOLE.id()));
        check(violations, PreCollapseFacility.ANOMALY_ID, "insertable only with Vaults of Knowledge",
                definition -> definition.insertable() && VaultsOfKnowledgeCompat.MOD_ID.equals(definition.requiredMod()));
        check(violations, RemnantNexusStation.ANOMALY_ID, "a station kept in the remnant expanse", biomeStationOf("remnant_expanse"));
        check(violations, DomainMothership.ANOMALY_ID, "a station kept in the derelict graveyard", biomeStationOf("derelict_graveyard"));

        assertEquals(List.of(), violations);
    }

    @Test
    void theCatalystTableLoadsWithoutProblems() throws Exception {
        assertEquals(List.of(), AtlasCatalysts.register(ProjectFiles.csvRows(AtlasCatalysts.PATH)));
    }

    @Test
    void everyCatalystHasASpecialItemRow() throws Exception {
        AtlasCatalysts.register(ProjectFiles.csvRows(AtlasCatalysts.PATH));
        Set<String> specialItemIds = idsIn(SPECIAL_ITEMS_PATH);
        List<String> violations = AtlasCatalysts.all().stream().map(AtlasCatalysts.Catalyst::itemId).filter(id -> !specialItemIds.contains(id)).toList();

        assertEquals(List.of(), violations);
    }

    @Test
    void everySpecialItemUsingTheCatalystPluginHasACatalystRowAndTheShatteredTerminusStaysRetired() throws Exception {
        Set<String> catalystIds = idsIn(AtlasCatalysts.PATH);
        List<String> violations = new ArrayList<>();
        boolean terminusRetired = false;
        JSONArray specialItems = ProjectFiles.csvRows(SPECIAL_ITEMS_PATH);
        for (int index = 0; index < specialItems.length(); index++) {
            JSONObject row = specialItems.getJSONObject(index);
            String id = row.optString("id");
            if (row.optString("plugin").endsWith(CATALYST_PLUGIN_SUFFIX) && !catalystIds.contains(id)) {
                violations.add(id + " uses the catalyst plugin but has no catalyst row");
            }
            if (SHATTERED_TERMINUS.equals(id)) {
                terminusRetired = Set.of(row.optString("tags").replace(" ", "").split(",")).contains(RetiredItems.RETIRED_ID_TAG);
            }
        }
        if (catalystIds.contains(SHATTERED_TERMINUS) || !terminusRetired) {
            violations.add(SHATTERED_TERMINUS + " should keep only a retired special item row");
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theFacilitySurveyLoadsOnlyWithVaultsOfKnowledgeAndNeverDrops() throws Exception {
        List<String> violations = new ArrayList<>();
        AtlasCatalysts.register(ProjectFiles.csvRows(AtlasCatalysts.PATH));
        if (AtlasCatalysts.byItemId(FACILITY_SURVEY) != null) {
            violations.add("loads without Vaults of Knowledge");
        }
        game.enableMods(VaultsOfKnowledgeCompat.MOD_ID);
        AtlasCatalysts.register(ProjectFiles.csvRows(AtlasCatalysts.PATH));
        AtlasCatalysts.Catalyst survey = AtlasCatalysts.byItemId(FACILITY_SURVEY);
        if (survey == null || !PreCollapseFacility.ANOMALY_ID.equals(survey.anomalyId()) || survey.weight() != 0f) {
            violations.add("should load with Vaults of Knowledge as a facility catalyst that never drops: " + survey);
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theHypershuntSurveyIsAStarSurveyForTheHypershunt() throws Exception {
        AtlasCatalysts.register(ProjectFiles.csvRows(AtlasCatalysts.PATH));
        AtlasCatalysts.Catalyst survey = AtlasCatalysts.byItemId(HYPERSHUNT_SURVEY);
        List<String> violations = new ArrayList<>();
        if (survey == null || survey.effect() != AtlasCatalysts.Effect.STAR || survey.family() != AtlasCatalysts.Family.SURVEY
                || !CoronalHypershunt.ANOMALY_ID.equals(survey.anomalyId())) {
            violations.add(HYPERSHUNT_SURVEY + " is " + survey);
        }

        assertEquals(List.of(), violations);
    }
}
