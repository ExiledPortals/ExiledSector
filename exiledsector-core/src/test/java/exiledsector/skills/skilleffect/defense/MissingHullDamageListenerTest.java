package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MissingHullDamageListenerTest {

    private final ShipAPI ship = TestShip.ship("eradicator").dynamic(MissingHullDamageListener.DAMAGE_PERCENT_KEY, 1f).build();
    private final MutableStat ballisticDamage = ship.getMutableStats().getBallisticWeaponDamageMult();
    private final MutableStat missileDamage = ship.getMutableStats().getMissileWeaponDamageMult();
    private final MutableStat energyDamage = ship.getMutableStats().getEnergyWeaponDamageMult();
    private final MissingHullDamageListener listener = new MissingHullDamageListener(ship);

    private static float hullLevelMissing(float steps) {
        return 1f - steps * MissingHullDamageListener.MISSING_HULL_PERCENT_PER_STEP / 100f;
    }

    @Test
    void stepsCountEveryStepOfHullMissingUpToTheMaximum() {
        assertEquals(0, MissingHullDamageListener.steps(1f));
        assertEquals(0, MissingHullDamageListener.steps(hullLevelMissing(0.75f)));
        assertEquals(1, MissingHullDamageListener.steps(hullLevelMissing(1f)));
        assertEquals(10, MissingHullDamageListener.steps(hullLevelMissing(10f)));
        assertEquals(MissingHullDamageListener.MAX_STEPS, MissingHullDamageListener.steps(hullLevelMissing(MissingHullDamageListener.MAX_STEPS)));
        assertEquals(MissingHullDamageListener.MAX_STEPS, MissingHullDamageListener.steps(0f));
    }

    @Test
    void ballisticAndMissileDamageFollowTheMissingHullAndEnergyStaysUntouched() {
        ship.setHitpoints(600f);
        listener.advance(0.1f);
        float expectedPercent = MissingHullDamageListener.steps(0.6f);
        assertEquals(expectedPercent, ballisticDamage.getPercentMod(), 1e-4f);
        assertEquals(expectedPercent, missileDamage.getPercentMod(), 1e-4f);
        assertEquals(0f, energyDamage.getPercentMod(), 1e-4f);

        ship.setHitpoints(1000f);
        listener.advance(0.1f);
        assertEquals(0f, ballisticDamage.getPercentMod(), 1e-4f);
        assertEquals(0f, missileDamage.getPercentMod(), 1e-4f);
    }
}
