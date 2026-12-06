package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.skirmish.FactionSkirmish;
import exiledsector.charts.atlas.AtlasAnomalyCandidate;
import exiledsector.charts.atlas.AtlasData;
import exiledsector.charts.atlas.AtlasDecoration;
import exiledsector.charts.atlas.AtlasRegion;
import exiledsector.charts.atlas.AtlasTraits;
import exiledsector.charts.atlas.TestAtlasData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtlasTableDataTest {

    private static final String OLD_TERRITORY_EXCLUSIONS_PATH = "data/config/exiledSector/chart_skirmish_factions.csv";
    private static final List<String> NEUTRAL_FACTIONS = List.of("derelict", "remnant", "rat_abyssals", "threat", "dweller");

    private Map<String, Integer> problemsByTable;

    @BeforeEach
    void loadShippedTables() throws Exception {
        ChartTables.loadShipped();
        ChartTables.loadFeatures();
        ChartTables.loadAnomalies();
        problemsByTable = TestAtlasData.loadShipped();
    }

    @Test
    void everyAtlasTableLoadsWithoutProblems() {
        assertEquals(Map.of(), problemsByTable);
    }

    @Test
    void noAtlasAnomalyHasAChanceRowOfItsOwn() {
        List<String> violations = AtlasData.rules().anomalies().stream().filter(candidate -> candidate.ownChance() != null)
                .map(AtlasAnomalyCandidate::id).toList();

        assertEquals(List.of(), violations);
    }

    @Test
    void everyDecorationSpriteSitsUnderGraphics() {
        List<String> violations = new ArrayList<>();
        for (AtlasRegion region : AtlasData.rules().regions()) {
            for (String decorationId : AtlasData.ambience(region.id()).decorations().keySet()) {
                AtlasDecoration decoration = AtlasData.decoration(decorationId);
                decoration.sprites().stream().filter(path -> !path.startsWith("graphics/")).forEach(path -> violations.add(decorationId + " draws " + path));
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theNormalRegionHoldsNoNeutralFaction() {
        Set<String> normalFactions = AtlasData.rules().normalRegion().factionWeights().keySet();

        assertEquals(List.of(), NEUTRAL_FACTIONS.stream().filter(normalFactions::contains).toList());
    }

    @Test
    void everyAnomalyBiomesEntryNamesAnAtlasRegion() {
        List<String> violations = new ArrayList<>();
        for (ChartAnomalies.Definition definition : ChartAnomalies.definitions()) {
            definition.biomes().stream().filter(biome -> !AtlasData.knowsRegion(biome)).forEach(biome -> violations.add(definition.id() + " names " + biome));
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theAtlasNeverRollsASkirmishOnItsOwn() {
        List<String> violations = new ArrayList<>();
        AtlasTraits hegemonySpace = new AtlasTraits(5f, AtlasRegion.NORMAL, "hegemony", "compact", Set.of(), null, null);
        AtlasData.rules().anomalies().stream().filter(candidate -> candidate.id().equals(FactionSkirmish.ANOMALY_ID))
                .filter(candidate -> candidate.weighting().weightFor(hegemonySpace, 1f) != 0f).forEach(candidate -> violations.add("the atlas weighs it"));
        ChartAnomalies.Definition definition = ChartAnomalies.definition(FactionSkirmish.ANOMALY_ID);
        if (definition == null || definition.openingChance() != 0f) {
            violations.add("a chart can open with it");
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theOldTerritoryExclusionListStaysEmptyForModsThatStillMergeIntoIt() throws Exception {
        List<String> lines = Files.readAllLines(ProjectFiles.gameFile(OLD_TERRITORY_EXCLUSIONS_PATH)).stream().filter(line -> !line.isBlank()).toList();

        assertEquals(1, lines.size(), String.join("\n", lines));
    }
}
