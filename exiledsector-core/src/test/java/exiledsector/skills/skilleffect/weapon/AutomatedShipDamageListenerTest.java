package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AutomatedShipDamageListenerTest {

    private static ShipAPI ship(String id, int owner, boolean automated) {
        TestShip ship = TestShip.ship(id).owner(owner);
        if (automated) {
            ship.mods(HullMods.AUTOMATED);
        }
        return ship.build();
    }

    private static AutomatedShipDamageListener listener(float percent) {
        return new AutomatedShipDamageListener(TestShip.ship("pather").dynamic(AutomatedShipDamageListener.DAMAGE_PERCENT_KEY, percent).build());
    }

    @Test
    void hitsOnEnemyAutomatedShipsDealTheBonusDamage() {
        DamageAPI hit = damage();

        String modId = listener(40f).modifyDamageDealt(null, ship("remnant", 1, true), hit, new Vector2f(), false);

        assertEquals("exiledSector_automatedShipDamage_pather", modId);
        verify(hit.getModifier()).modifyPercent(modId, 40f);
    }

    @Test
    void automatedTaggedHullsCountAsAutomatedShips() {
        ShipAPI moddedDrone = TestShip.ship("modded drone").enemy()
                .variant(TestVariant.of(TestHullSpec.hullSpec().tags(HullMods.AUTOMATED).build())).build();
        DamageAPI hit = damage();

        String modId = listener(40f).modifyDamageDealt(null, moddedDrone, hit, new Vector2f(), false);

        verify(hit.getModifier()).modifyPercent(modId, 40f);
    }

    @Test
    void crewedTargetsAlliesAndNonShipsGetNoBonus() {
        AutomatedShipDamageListener listener = listener(40f);
        DamageAPI hit = damage();

        assertNull(listener.modifyDamageDealt(null, ship("crewed", 1, false), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, ship("allied drone", 0, true), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, ship("neutral", 100, true), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, null, hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }

    @Test
    void aShipWithoutTheEffectLeavesTheHitAlone() {
        DamageAPI hit = damage();

        assertNull(listener(0f).modifyDamageDealt(null, ship("remnant", 1, true), hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }
}
