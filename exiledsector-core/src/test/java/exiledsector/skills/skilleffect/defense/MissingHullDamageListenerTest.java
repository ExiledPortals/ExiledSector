package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MissingHullDamageListenerTest {

    private final MutableStat ballisticDamage = new MutableStat(1f);
    private final MutableStat missileDamage = new MutableStat(1f);
    private final MutableStat energyDamage = new MutableStat(1f);
    private final float[] hullLevel = {1f};
    private final MissingHullDamageListener listener;

    MissingHullDamageListenerTest() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS);
        when(stats.getBallisticWeaponDamageMult()).thenReturn(ballisticDamage);
        when(stats.getMissileWeaponDamageMult()).thenReturn(missileDamage);
        when(stats.getEnergyWeaponDamageMult()).thenReturn(energyDamage);
        ShipAPI ship = CombatTestShips.ship(stats).id("eradicator").owner(0)
                .dynamic(Map.of(MissingHullDamageListener.DAMAGE_PERCENT_KEY, 1f)).alive().at(new Vector2f()).build();
        when(ship.getHullLevel()).thenAnswer(call -> hullLevel[0]);
        listener = new MissingHullDamageListener(ship);
    }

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
        hullLevel[0] = 0.6f;
        listener.advance(0.1f);
        assertEquals(10f, ballisticDamage.getPercentMod(), 1e-4f);
        assertEquals(10f, missileDamage.getPercentMod(), 1e-4f);
        assertEquals(0f, energyDamage.getPercentMod(), 1e-4f);

        hullLevel[0] = 1f;
        listener.advance(0.1f);
        assertEquals(0f, ballisticDamage.getPercentMod(), 1e-4f);
        assertEquals(0f, missileDamage.getPercentMod(), 1e-4f);
    }
}
