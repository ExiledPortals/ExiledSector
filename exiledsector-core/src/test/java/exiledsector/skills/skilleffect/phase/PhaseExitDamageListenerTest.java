package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

class PhaseExitDamageListenerTest {

    private static final String AMBUSH_MOD_ID = "exiledSector_phaseExitWeaponDamage_afflictor";

    private static ShipAPI phaseShip(float damagePercent) {
        return TestShip.ship("afflictor").dynamic(PhaseExitDamageListener.DAMAGE_PERCENT_KEY, damagePercent).build();
    }

    @Test
    void leavingPhaseGivesTheFullBonusAndTapersItAway() {
        ShipAPI ship = phaseShip(25f);
        MutableShipStatsAPI stats = ship.getMutableStats();
        PhaseExitDamageListener listener = new PhaseExitDamageListener(ship);

        when(ship.isPhased()).thenReturn(true);
        listener.advance(0.1f);
        assertNull(stats.getEnergyWeaponDamageMult().getPercentStatMod(AMBUSH_MOD_ID));

        when(ship.isPhased()).thenReturn(false);
        listener.advance(0f);
        assertEquals(25f, stats.getEnergyWeaponDamageMult().getPercentStatMod(AMBUSH_MOD_ID).getValue(), 1e-4f);
        assertEquals(25f, stats.getBallisticWeaponDamageMult().getPercentStatMod(AMBUSH_MOD_ID).getValue(), 1e-4f);

        listener.advance(PhaseExitDamageListener.TAPER_SECONDS / 2f);
        assertEquals(12.5f, stats.getMissileWeaponDamageMult().getPercentStatMod(AMBUSH_MOD_ID).getValue(), 1e-4f);

        listener.advance(PhaseExitDamageListener.TAPER_SECONDS / 2f);
        assertNull(stats.getEnergyWeaponDamageMult().getPercentStatMod(AMBUSH_MOD_ID));
    }

    @Test
    void increasedDurationStretchesTheTaper() {
        ShipAPI ship = phaseShip(25f);
        MutableShipStatsAPI stats = ship.getMutableStats();
        TestShip.setDynamic(ship, PhaseExitDamageListener.DURATION_PERCENT_KEY, 100f);
        PhaseExitDamageListener listener = new PhaseExitDamageListener(ship);
        when(ship.isPhased()).thenReturn(true);
        listener.advance(0.1f);
        when(ship.isPhased()).thenReturn(false);
        listener.advance(0f);

        listener.advance(PhaseExitDamageListener.TAPER_SECONDS);
        assertEquals(12.5f, stats.getEnergyWeaponDamageMult().getPercentStatMod(AMBUSH_MOD_ID).getValue(), 1e-4f);

        listener.advance(PhaseExitDamageListener.TAPER_SECONDS);
        assertNull(stats.getEnergyWeaponDamageMult().getPercentStatMod(AMBUSH_MOD_ID));
    }

    @Test
    void aDestroyedShipLosesTheBonusAtOnce() {
        ShipAPI ship = phaseShip(25f);
        PhaseExitDamageListener listener = new PhaseExitDamageListener(ship);
        when(ship.isPhased()).thenReturn(true);
        listener.advance(0.1f);
        when(ship.isPhased()).thenReturn(false);
        listener.advance(0f);

        when(ship.isAlive()).thenReturn(false);
        listener.advance(0.1f);
        assertNull(ship.getMutableStats().getEnergyWeaponDamageMult().getPercentStatMod(AMBUSH_MOD_ID));
    }
}
