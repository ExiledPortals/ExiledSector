package exiledsector.items.weapon;

import exiledsector.ProjectFiles;
import exiledsector.data.CsvRows;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.tags.ThemeTagsExtension;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(ThemeTagsExtension.class)
class WeaponModifierTagsTest {

    @Test
    void everyWeaponPoolLineCarriesShipThemeTagsSoInfusedCraftingCanTargetIt() throws Exception {
        JSONArray rows = ProjectFiles.csvRows(UnlockedWeapons.MODIFIERS_PATH);
        assertFalse(rows.length() == 0);
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String modifierId = row.getString("id");
            List<String> tags = CsvRows.entries(row.getString("tags"));
            assertFalse(tags.isEmpty() || tags.contains("none"), modifierId);
            for (String tag : tags) {
                assertTrue(ThemeTags.allows(tag, ThemeTagScope.SHIP), modifierId + " " + tag);
            }
        }
    }
}
