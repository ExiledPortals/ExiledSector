package exiledsector.skills;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShipFactsModulesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static ShipHullSpecAPI hull(boolean withModuleSlot) {
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(slot.isStationModule()).thenReturn(withModuleSlot);
        ShipHullSpecAPI hullSpec = TestHullSpec.of(HullSize.CRUISER);
        when(hullSpec.getAllWeaponSlotsCopy()).thenReturn(List.of(slot));
        return hullSpec;
    }

    @Test
    void playerFactsSeeModulesFromTheHullsStationModuleSlots() {
        assertTrue(ShipFacts.of(hull(true), id -> false, id -> false).hasModules());
        assertFalse(ShipFacts.of(hull(false), id -> false, id -> false).hasModules());
    }

    @Test
    void npcFactsLookUpTheHullToSeeModules() {
        ShipProfile profile = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(500f).build();
        ShipHullSpecAPI plated = hull(true);
        ShipHullSpecAPI plain = hull(false);
        when(game.settings().getHullSpec("tania_argentavis_main")).thenReturn(plated);
        when(game.settings().getHullSpec("eagle")).thenReturn(plain);

        assertTrue(profile.facts(id -> false, "tania_argentavis_main", id -> false).hasModules());
        assertFalse(profile.facts(id -> false, "eagle", id -> false).hasModules());
        assertFalse(profile.facts(id -> false, null, id -> false).hasModules());
    }
}
