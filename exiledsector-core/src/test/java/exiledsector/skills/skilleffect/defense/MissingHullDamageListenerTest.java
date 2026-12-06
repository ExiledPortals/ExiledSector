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

    @Test
    void stepsCountEveryFourPercentOfHullMissingUpToTwenty() {
        assertEquals(0, MissingHullDamageListener.steps(1f));
        assertEquals(0, MissingHullDamageListener.steps(0.97f));
        assertEquals(1, MissingHullDamageListener.steps(0.96f));
        assertEquals(10, MissingHullDamageListener.steps(0.6f));
        assertEquals(20, MissingHullDamageListener.steps(0.2f));
        assertEquals(20, MissingHullDamageListener.steps(0f));
    }

    @Test
    void ballisticAndMissileDamageFollowTheMissingHullAndEnergyStaysUntouched() {
        ship.setHitpoints(600f);
        listener.advance(0.1f);
        assertEquals(10f, ballisticDamage.getPercentMod(), 1e-4f);
        assertEquals(10f, missileDamage.getPercentMod(), 1e-4f);
        assertEquals(0f, energyDamage.getPercentMod(), 1e-4f);

        ship.setHitpoints(1000f);
        listener.advance(0.1f);
        assertEquals(0f, ballisticDamage.getPercentMod(), 1e-4f);
        assertEquals(0f, missileDamage.getPercentMod(), 1e-4f);
    }
}
