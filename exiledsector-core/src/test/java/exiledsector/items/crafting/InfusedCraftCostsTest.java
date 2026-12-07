package exiledsector.items.crafting;

import exiledsector.TestCsv;
import exiledsector.skills.tags.ThemeTagsExtension;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(ThemeTagsExtension.class)
class InfusedCraftCostsTest {

    private static final String THREAT = "exiledSector_threat_feedstock";
    private static final String PHASE = "exiledSector_phase_feedstock";

    private static void loadCosts(JSONArray rows) {
        TestCsv.load(InfusedCraftCosts.TAG_COLUMN, InfusedCraftCosts.dataPath(), rows, InfusedCraftCosts::load);
    }

    @Test
    void rowsThatAreNotThemeTagsOrNameNoFeedstockAreSkipped() throws Exception {
        loadCosts(new JSONArray()
                .put(new JSONObject().put("tag", "not_a_tag").put("feedstock", THREAT).put("reforge_with_tag", "10"))
                .put(new JSONObject().put("tag", "flux").put("feedstock", "").put("reforge_with_tag", "10"))
                .put(new JSONObject().put("tag", "phase").put("feedstock", PHASE).put("reforge_with_tag", "10")));

        assertEquals(List.of("phase"), InfusedCraft.REFORGE_WITH_TAG.tags());
        assertEquals(List.of(), InfusedCraft.ADD_AND_REMOVE.tags());
    }
}
