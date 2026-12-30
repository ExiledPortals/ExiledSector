package exiledsector.skills.npc.weapon;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcWeaponOverridesTest {

    private static void load(JSONArray rows) {
        TestCsv.load(NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH, rows, NpcWeaponOverrides::load);
    }

    @Test
    void everyShippedRowOverridesSomething() throws Exception {
        JSONArray rows = ProjectFiles.csvRows(NpcWeaponOverrides.DATA_PATH);
        load(rows);

        for (int index = 0; index < rows.length(); index++) {
            String weaponId = rows.getJSONObject(index).optString(NpcWeaponOverrides.WEAPON_COLUMN);
            assertNotNull(NpcWeaponOverrides.overrideFor(weaponId), weaponId + " overrides nothing");
        }
    }

    @Test
    void badCellsAreIgnoredAndTheRestKept() throws Exception {
        load(new JSONArray("[{\"weapon\": \"chain_gun\", \"family\": \"beam\", \"disable\": \"0.8\", \"burst\": \"-0.1\", \"shield_spike\": \"high\"},"
                + "{\"weapon\": \"odd_gun\", \"family\": \"laser\", \"range\": \"far\"},"
                + "{\"weapon\": \"scripted_missile\", \"shield_spike\": \"0.7\"},"
                + "{\"weapon\": \"wing_gun\", \"family\": \"strikecraft\"},"
                + "{\"weapon\": \"wing_beam\", \"family\": \"strikecraft\", \"disable\": \"0.5\"}]"));

        NpcWeaponOverride chainGun = NpcWeaponOverrides.overrideFor("chain_gun");
        assertEquals(NpcWeaponFamily.BEAM, chainGun.family());
        assertEquals(0.8f, chainGun.scoreByAxis().get(NpcWeaponAxis.DISABLE));
        assertNull(chainGun.scoreByAxis().get(NpcWeaponAxis.BURST));
        assertNull(chainGun.shieldSpike());
        assertEquals(0.7f, NpcWeaponOverrides.overrideFor("scripted_missile").shieldSpike());
        assertNull(NpcWeaponOverrides.overrideFor("odd_gun"));
        assertNull(NpcWeaponOverrides.overrideFor("wing_gun"));
        assertNull(NpcWeaponOverrides.overrideFor("wing_beam").family());
        assertNull(NpcWeaponOverrides.overrideFor(null));
    }
}
