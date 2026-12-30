package exiledsector.charts.content;

import exiledsector.ProjectFiles;
import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.skills.progression.ShipLevelConfig;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartContentDataTest {

    @Test
    void theShippedTierTableCoversEveryTierAndGetsHarderEachTier() throws Exception {
        ChartTiers.register(ChartTables.csvRows(ChartTiers.PATH));

        ChartTier previous = null;
        for (int tier = ChartTiers.LOWEST_TIER; tier <= ChartTiers.HIGHEST_DROP_TIER; tier++) {
            ChartTier current = ChartTiers.forTier(tier);
            assertEquals(tier, current.tier());
            assertNotEquals(ChartTier.fallback(tier), current, "tier " + tier + " should come from the CSV");
            if (previous != null) {
                assertTrue(current.fleetSize() > previous.fleetSize(), "fleet size rises at tier " + tier);
                for (ChartPoi.Kind kind : ChartPoi.Kind.values()) {
                    assertTrue(current.siteBudget(kind) >= previous.siteBudget(kind), kind + " budget never drops at tier " + tier);
                }
                assertTrue(current.levelMin() > previous.levelMin(), "the lowest level rises at tier " + tier);
                assertTrue(current.levelMax() > previous.levelMax(), "the highest level rises at tier " + tier);
                assertTrue(current.bossSize() > previous.bossSize(), "boss size rises at tier " + tier);
            }
            assertTrue(current.boss(), "tier " + tier + " has a boss");
            assertTrue(ChartTier.fallback(tier).boss(), "built-in tier " + tier + " has a boss");
            assertTrue(current.levelMax() <= ShipLevelConfig.DEFAULT_MAX_LEVEL, "tier " + tier + " fits under the default max level");
            assertTrue(current.fleetSize() <= ChartContentPlanner.FLEET_SIZE_CAP, "tier " + tier + " fleets fit under the size cap");
            assertTrue(current.bossSize() <= ChartContentPlanner.BOSS_SIZE_CAP, "tier " + tier + " boss fits under the size cap");
            previous = current;
        }
    }

    @Test
    void theShippedPointsOfInterestAllParse() throws Exception {
        JSONArray rows = ChartTables.csvRows(ChartPois.PATH);
        ChartPois.register(rows);

        assertEquals(rows.length(), ChartPois.all().size());
        for (ChartPoi poi : ChartPois.all()) {
            assertTrue(poi.cost() > 0f, poi.id());
            if (poi.kind() == ChartPoi.Kind.DERELICT) {
                assertTrue(ChartPois.DERELICT_TYPES.contains(poi.derelictType()), poi.id());
            }
        }
        assertTrue(ChartPois.lootAt(ChartPois.all(), 1).stream().allMatch(poi -> poi.allowedAt(1)));
    }

    @Test
    void everyChartSalvageSpecHasAHullItemDropRule() throws Exception {
        ChartPois.register(ChartTables.csvRows(ChartPois.PATH));
        Set<String> dropSites = new HashSet<>();
        JSONArray salvageRows = ChartTables.csvRows("data/config/exiledSector/item_salvage.csv");
        for (int i = 0; i < salvageRows.length(); i++) {
            dropSites.add(salvageRows.getJSONObject(i).optString("site"));
        }

        for (ChartPoi poi : ChartPois.all()) {
            Set<String> sites = poi.requiredMod().isEmpty() ? dropSites : compatDropSites(poi.requiredMod());
            assertTrue(sites.contains(poi.specForSalvage()), poi.id() + " drops no hull items: " + poi.specForSalvage());
        }
    }

    @Test
    void everyBiomeSiteNamesAnAtlasRegionAndShipsItsOwnEntitySalvageSpecAndName() throws Exception {
        ChartPois.register(ChartTables.csvRows(ChartPois.PATH));
        Set<String> regionIds = columnOf(ChartTables.csvRows("data/config/exiledSector/atlas_regions.csv"), "id");
        Set<String> salvageSpecs = columnOf(ChartTables.csvRows("data/campaign/procgen/salvage_entity_gen_data.csv"), "id");
        String entities = Files.readString(ProjectFiles.projectRoot().resolve("data/config/custom_entities.json"), StandardCharsets.UTF_8);
        String names = Files.readString(ProjectFiles.projectRoot().resolve("data/strings/exiledSector/starCharts/en.json"), StandardCharsets.UTF_8);

        List<ChartPoi> biomeSites = ChartPois.all().stream().filter(poi -> !poi.biomes().isEmpty()).toList();
        assertFalse(biomeSites.isEmpty());
        for (ChartPoi poi : biomeSites) {
            assertTrue(regionIds.containsAll(poi.biomes()), poi.id() + " " + poi.biomes());
            assertTrue(entities.contains("\"" + poi.entityType() + "\":{"), poi.entityType());
            assertTrue(salvageSpecs.contains(poi.specForSalvage()), poi.specForSalvage());
            assertTrue(names.contains("\"chart.poi." + poi.id() + ".name\""), poi.id());
        }
    }

    private static Set<String> columnOf(JSONArray rows, String column) throws Exception {
        Set<String> values = new HashSet<>();
        for (int i = 0; i < rows.length(); i++) {
            values.add(rows.getJSONObject(i).optString(column));
        }
        return values;
    }

    private static Set<String> compatDropSites(String modId) throws Exception {
        Set<String> sites = new HashSet<>();
        JSONArray rows = ChartTables.csvRows("data/config/exiledSector/compat/salvage/" + modId + ".csv");
        for (int i = 0; i < rows.length(); i++) {
            sites.add(rows.getJSONObject(i).optString("site"));
        }
        return sites;
    }
}
