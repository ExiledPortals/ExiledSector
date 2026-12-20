package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcFastHullsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static ShipHullSpecAPI hull(String hullId, HullSize hullSize, float maxSpeed) {
        return TestHullSpec.hullSpec(hullId).hullSize(hullSize).maxSpeed(maxSpeed).build();
    }

    private void load(List<ShipHullSpecAPI> hulls) {
        when(game.settings().getAllShipHullSpecs()).thenReturn(hulls);
        hulls.forEach(hull -> when(game.settings().getHullSpec(hull.getHullId())).thenReturn(hull));
    }

    private static List<ShipHullSpecAPI> frigates(float... speeds) {
        List<ShipHullSpecAPI> hulls = new ArrayList<>();
        for (int index = 0; index < speeds.length; index++) {
            hulls.add(hull("frigate_" + index, HullSize.FRIGATE, speeds[index]));
        }
        return hulls;
    }

    @Test
    void theThresholdIsTheSlowestSpeedInTheFastestQuarterOfEachSize() {
        List<ShipHullSpecAPI> hulls = frigates(100f, 120f, 140f, 160f, 180f, 200f, 220f, 240f);
        hulls.add(hull("cruiser_a", HullSize.CRUISER, 50f));
        hulls.add(hull("cruiser_b", HullSize.CRUISER, 70f));
        hulls.add(hull("cruiser_c", HullSize.CRUISER, 60f));
        load(hulls);

        assertEquals(220f, NpcFastHulls.thresholds().get(HullSize.FRIGATE));
        assertEquals(70f, NpcFastHulls.thresholds().get(HullSize.CRUISER));
        assertNull(NpcFastHulls.thresholds().get(HullSize.CAPITAL_SHIP));
    }

    @Test
    void hullsAtOrAboveTheirSizesThresholdAreFast() {
        load(frigates(100f, 120f, 140f, 160f, 180f, 200f, 220f, 240f));

        assertTrue(NpcFastHulls.fast("frigate_7"));
        assertTrue(NpcFastHulls.fast("frigate_6"));
        assertFalse(NpcFastHulls.fast("frigate_5"));
        assertFalse(NpcFastHulls.fast("missing"));
    }

    @Test
    void stationsModulesCivilianHullsAndFightersNeverCountAndDHullsAreLeftOutOfTheThresholdOnly() {
        List<ShipHullSpecAPI> hulls = frigates(100f, 110f, 120f, 130f);
        hulls.add(TestHullSpec.hullSpec("station").hullSize(HullSize.FRIGATE).maxSpeed(500f).hints(ShipTypeHints.STATION).build());
        hulls.add(TestHullSpec.hullSpec("module").hullSize(HullSize.FRIGATE).maxSpeed(500f).hints(ShipTypeHints.MODULE).build());
        hulls.add(TestHullSpec.hullSpec("freighter").hullSize(HullSize.FRIGATE).maxSpeed(500f).hints(ShipTypeHints.CIVILIAN).build());
        hulls.add(TestHullSpec.hullSpec("wasp").hullSize(HullSize.FIGHTER).maxSpeed(500f).build());
        hulls.add(TestHullSpec.hullSpec("frigate_d").hullSize(HullSize.FRIGATE).maxSpeed(500f).dHull().build());
        load(hulls);

        assertEquals(130f, NpcFastHulls.thresholds().get(HullSize.FRIGATE));
        assertFalse(NpcFastHulls.fast("freighter"));
        assertFalse(NpcFastHulls.fast("wasp"));
        assertTrue(NpcFastHulls.fast("frigate_d"));
    }
}
