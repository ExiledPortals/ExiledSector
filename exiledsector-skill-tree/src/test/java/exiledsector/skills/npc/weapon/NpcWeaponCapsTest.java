package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcWeaponCapsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI graviton = TestWeaponSpec.weapon("gravitonbeam").build();
    private final WeaponSpecAPI laser = TestWeaponSpec.weapon("pulselaser").build();

    @Test
    void aCapIsAWholeNumberOfZeroOrMoreAndOtherRowsAreSkipped() throws Exception {
        List<String> problems = NpcWeaponCaps.register(new JSONArray("["
                + "{\"weapon\": \"gravitonbeam\", \"max_per_ship\": \"3\"},"
                + "{\"weapon\": \"hil\", \"max_per_ship\": \"0\"},"
                + "{\"weapon\": \"tachyonlance\", \"max_per_ship\": \"2.5\"},"
                + "{\"weapon\": \"ionbeam\", \"max_per_ship\": \"lots\"}]"));

        assertEquals(List.of("tachyonlance skipped: its max_per_ship '2.5' is not a whole number of 0 or more",
                "ionbeam skipped: its max_per_ship 'lots' is not a whole number of 0 or more"), problems);
        assertEquals(3, NpcWeaponCaps.maxPerShip("gravitonbeam"));
        assertEquals(0, NpcWeaponCaps.maxPerShip("hil"));
        assertNull(NpcWeaponCaps.maxPerShip("tachyonlance"));
        assertNull(NpcWeaponCaps.maxPerShip("pulselaser"));
    }

    @Test
    void copiesPastTheCapCountAgainstTheFitAndAFitMayNotGainMore() throws Exception {
        NpcWeaponCaps.register(new JSONArray("[{\"weapon\": \"gravitonbeam\", \"max_per_ship\": \"3\"}]"));
        List<WeaponSpecAPI> five = List.of(graviton, graviton, graviton, graviton, graviton);
        List<WeaponSpecAPI> four = List.of(graviton, graviton, graviton, graviton, laser);
        List<WeaponSpecAPI> three = List.of(graviton, graviton, graviton, laser, laser);

        assertEquals("gravitonbeam", NpcWeaponCaps.overCapWeaponId(five));
        assertEquals(2, NpcWeaponCaps.copiesOverCap(five));
        assertNull(NpcWeaponCaps.overCapWeaponId(three));
        assertTrue(NpcWeaponCaps.keeps(five, four));
        assertTrue(NpcWeaponCaps.keeps(three, three));
        assertFalse(NpcWeaponCaps.keeps(three, four));
    }
}
