package exiledsector.skills.npc.weapon;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.data.CsvRows;
import exiledsector.skills.tags.RealThemeTags;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcAxisTagsTest {

    @BeforeEach
    void loadThemeTags() throws Exception {
        RealThemeTags.load();
    }

    private static void load(JSONArray rows) {
        TestCsv.load(NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, rows, NpcAxisTags::load);
    }

    @Test
    void shippedTableNamesOnlyRealTagsForEveryAxis() throws Exception {
        JSONArray rows = ProjectFiles.csvRows(NpcAxisTags.DATA_PATH);
        load(rows);

        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            assertFalse(NpcAxisTags.tagsFor(axis).isEmpty(), axis.id() + " has no tags");
        }
        int listedTags = 0;
        for (int index = 0; index < rows.length(); index++) {
            listedTags += CsvRows.entries(rows.getJSONObject(index).optString("tags")).size();
        }
        int loadedTags = 0;
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            loadedTags += NpcAxisTags.tagsFor(axis).size();
        }
        assertEquals(listedTags, loadedTags, "every listed tag should be a real theme or NPC tag");
        assertTrue(NpcAxisTags.tagsFor(NpcWeaponAxis.POINT_DEFENSE).containsKey("anti_fighter"));
        assertTrue(NpcAxisTags.axesServedBy("burst").contains(NpcWeaponAxis.BURST));
    }

    @Test
    void unknownTagsAndAxesAreIgnored() throws Exception {
        load(new JSONArray("[{\"axis\": \"burst\", \"tags\": \"burst; nonsense; ammo:0.5; range:-1\"},"
                + "{\"axis\": \"glamour\", \"tags\": \"burst\"},"
                + "{\"axis\": \"disable\", \"tags\": \"not_a_tag\"}]"));

        assertEquals(Map.of("burst", 1f, "ammo", 0.5f), NpcAxisTags.tagsFor(NpcWeaponAxis.BURST));
        assertEquals(Map.of(), NpcAxisTags.tagsFor(NpcWeaponAxis.DISABLE));
        assertEquals(Set.of(NpcWeaponAxis.BURST), NpcAxisTags.axesServedBy("burst"));
    }
}
