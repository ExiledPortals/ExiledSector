package exiledsector.compat;

import exiledsector.ExiledSector;
import exiledsector.charts.phasing.DisplacementTheorem;
import exiledsector.charts.phasing.PhaseDisplacementGate;
import exiledsector.items.starchart.WormholeTechItems;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static exiledsector.ProjectFiles.csvRows;
import static exiledsector.ProjectFiles.gameFile;
import static exiledsector.ProjectFiles.readJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VaultsOfKnowledgeTechRowsTest {

    private static final String DATABANK = "research_databank";
    private static final int VOK_LOWEST_TIER = 0;
    private static final int VOK_HIGHEST_TIER = 5;

    private static Map<String, Integer> itemCosts(String cell) {
        Map<String, Integer> costs = new HashMap<>();
        for (String pair : cell.split(",")) {
            String[] parts = pair.trim().split(":");
            assertEquals(2, parts.length, pair);
            costs.put(parts[0].trim(), Integer.parseInt(parts[1].trim()));
        }
        return costs;
    }

    @Test
    void theGatewayResearchRowsCostDatabanksAndTheirOwnItems() throws Exception {
        Set<String> specialItems = new HashSet<>();
        JSONArray items = csvRows("data/campaign/special_items.csv");
        for (int index = 0; index < items.length(); index++) {
            specialItems.add(items.getJSONObject(index).optString("id"));
        }
        Map<String, JSONObject> techs = new HashMap<>();
        JSONArray techRows = csvRows("data/campaign/aotd_tech_options.csv");
        for (int index = 0; index < techRows.length(); index++) {
            JSONObject row = techRows.getJSONObject(index);
            techs.put(row.getString("id"), row);
        }
        Map<String, String> ownItemByResearch = Map.of(
                VaultsOfKnowledgeCompat.GATEWAY_RESEARCH_ID, WormholeTechItems.BLUEPRINT,
                VaultsOfKnowledgeCompat.GATEWAY_ARRAY_RESEARCH_ID, WormholeTechItems.UPGRADE_ARRAY,
                VaultsOfKnowledgeCompat.GATEWAY_NEXUS_RESEARCH_ID, WormholeTechItems.UPGRADE_NEXUS,
                VaultsOfKnowledgeCompat.PHASE_GATE_RESEARCH_ID, DisplacementTheorem.ITEM_ID);
        ownItemByResearch.forEach((researchId, ownItem) -> {
            JSONObject row = techs.get(researchId);
            assertTrue(row != null, researchId + " is missing");
            Map<String, Integer> costs = itemCosts(row.optString("itemReqToResearch"));
            assertEquals(Set.of(DATABANK, ownItem), costs.keySet(), researchId);
            assertTrue(costs.get(DATABANK) > 0, researchId);
            assertEquals(1, costs.get(ownItem), researchId);
            assertTrue(specialItems.contains(ownItem), ownItem + " is not a special item");
        });
        assertEquals("none", techs.get(VaultsOfKnowledgeCompat.GATEWAY_RESEARCH_ID).getString("reqToResearchFirst"));
        assertEquals(VaultsOfKnowledgeCompat.GATEWAY_RESEARCH_ID,
                techs.get(VaultsOfKnowledgeCompat.GATEWAY_ARRAY_RESEARCH_ID).getString("reqToResearchFirst"));
        assertEquals(VaultsOfKnowledgeCompat.GATEWAY_ARRAY_RESEARCH_ID,
                techs.get(VaultsOfKnowledgeCompat.GATEWAY_NEXUS_RESEARCH_ID).getString("reqToResearchFirst"));
        JSONObject phaseGate = techs.get(VaultsOfKnowledgeCompat.PHASE_GATE_RESEARCH_ID);
        assertEquals(VaultsOfKnowledgeCompat.GATEWAY_NEXUS_RESEARCH_ID, phaseGate.getString("reqToResearchFirst"));
        assertEquals(PhaseDisplacementGate.INDUSTRY_ID + ":industry", phaseGate.getString("rewards"));
    }

    @Test
    void everyResearchRowUsesATierVaultsOfKnowledgeHas() throws Exception {
        JSONArray techRows = csvRows("data/campaign/aotd_tech_options.csv");
        for (int index = 0; index < techRows.length(); index++) {
            JSONObject row = techRows.getJSONObject(index);
            int tier = row.getInt("tier");
            assertTrue(tier >= VOK_LOWEST_TIER && tier <= VOK_HIGHEST_TIER, row.getString("id") + " has tier " + tier);
        }
    }

    @Test
    void everyResearchRowHasAShippedTechTreeIcon() throws Exception {
        JSONObject techIcons = readJson(gameFile("data/config/settings.json"))
                .getJSONObject("graphics").getJSONObject("ui_icons_tech_tree");
        JSONArray techRows = csvRows("data/campaign/aotd_tech_options.csv");
        for (int index = 0; index < techRows.length(); index++) {
            JSONObject row = techRows.getJSONObject(index);
            String iconId = row.getString("iconId");
            assertTrue(techIcons.has(iconId), row.getString("id") + " has no ui_icons_tech_tree entry " + iconId);
            assertTrue(Files.isRegularFile(gameFile(techIcons.getString(iconId))), iconId + " points at a missing file");
        }
    }

    @Test
    void everyResearchRowSitsInOurOwnResearchTab() throws Exception {
        JSONArray techRows = csvRows("data/campaign/aotd_tech_options.csv");
        for (int index = 0; index < techRows.length(); index++) {
            JSONObject row = techRows.getJSONObject(index);
            assertEquals(ExiledSector.MOD_ID, row.getString("modId"), row.getString("id"));
        }
    }

    @Test
    void everyPrerequisiteIsOurOwnResearchSittingBeforeTheResearchItUnlocks() throws Exception {
        Map<String, JSONObject> techs = new HashMap<>();
        JSONArray techRows = csvRows("data/campaign/aotd_tech_options.csv");
        for (int index = 0; index < techRows.length(); index++) {
            JSONObject row = techRows.getJSONObject(index);
            techs.put(row.getString("id"), row);
        }
        for (JSONObject row : techs.values()) {
            String prerequisites = row.getString("reqToResearchFirst");
            if ("none".equals(prerequisites)) {
                continue;
            }
            for (String prerequisiteId : prerequisites.split(",")) {
                JSONObject prerequisite = techs.get(prerequisiteId);
                assertTrue(prerequisite != null, row.getString("id") + " needs research outside our tab: " + prerequisiteId);
                int tier = row.getInt("tier");
                int prerequisiteTier = prerequisite.getInt("tier");
                boolean later = tier > prerequisiteTier
                        || tier == prerequisiteTier && row.getInt("columnNumber") > prerequisite.getInt("columnNumber");
                assertTrue(later, row.getString("id") + " does not sit after " + prerequisiteId);
            }
        }
    }

    @Test
    void noTwoResearchRowsShareATierSlot() throws Exception {
        Set<String> slots = new HashSet<>();
        JSONArray techRows = csvRows("data/campaign/aotd_tech_options.csv");
        for (int index = 0; index < techRows.length(); index++) {
            JSONObject row = techRows.getJSONObject(index);
            String slot = row.getInt("tier") + "/" + row.getInt("columnNumber") + "/" + row.getInt("rowNumber");
            assertTrue(slots.add(slot), row.getString("id") + " shares slot " + slot);
        }
    }
}
