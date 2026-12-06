package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.LostSectorCompat;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InertialSuperchargerListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @BeforeEach
    void setUp() {
        game.combat().shipGrid();
    }

    @Test
    void inertialDamageFollowsSpeedAndOnlyUpdatesWhenTheWholePercentChanges() {
        ShipAPI ship = TestShip.ship("a").dynamic(InertialSuperchargerListener.DAMAGE_PERCENT_PER_SPEED_KEY, 0.08f).build();
        MutableShipStatsAPI stats = ship.getMutableStats();
        MutableStat ballistic = mock(MutableStat.class);
        MutableStat energy = mock(MutableStat.class);
        MutableStat beam = mock(MutableStat.class);
        when(stats.getBallisticWeaponDamageMult()).thenReturn(ballistic);
        when(stats.getEnergyWeaponDamageMult()).thenReturn(energy);
        when(stats.getBeamWeaponDamageMult()).thenReturn(beam);
        InertialSuperchargerListener listener = new InertialSuperchargerListener(ship);

        ship.getVelocity().set(150f, 0f);
        listener.advance(0.016f);
        ship.getVelocity().set(151f, 0f);
        listener.advance(0.016f);

        verify(ballistic, times(1)).modifyPercent("exiledSector_inertialSupercharger_a", 12f);
        verify(energy, times(1)).modifyPercent("exiledSector_inertialSupercharger_a", 12f);
        verify(beam, times(1)).modifyPercent("exiledSector_inertialSupercharger_a", -12f);

        ship.getVelocity().set(0f, 0f);
        listener.advance(0.016f);

        verify(ballistic).unmodify("exiledSector_inertialSupercharger_a");
        verify(beam).unmodify("exiledSector_inertialSupercharger_a");
    }

    private void enableLostSector(boolean enabled) {
        game.modManager();
        if (enabled) {
            game.enableMods("lost_sector");
        }
    }

    private static ShipAPI augmentedInertialShip() {
        return TestShip.ship("a").mods(LostSectorCompat.AUGMENTED_SYSTEMS_HULLMOD_ID)
                .dynamic(Map.of(InertialSuperchargerListener.DAMAGE_PERCENT_PER_SPEED_KEY, 0.08f,
                        InertialSuperchargerListener.AUGMENTED_PROJECTILE_SPEED_KEY, 100f))
                .build();
    }

    @Test
    void withLostSectorAugmentedHullsAlsoGainProjectileSpeedFromTheDamageBonus() {
        enableLostSector(true);
        ShipAPI ship = augmentedInertialShip();
        InertialSuperchargerListener listener = new InertialSuperchargerListener(ship);

        MutableStat projectileSpeed = ship.getMutableStats().getProjectileSpeedMult();

        ship.getVelocity().set(150f, 0f);
        listener.advance(0.016f);
        assertEquals(12f, projectileSpeed.getPercentStatMod("exiledSector_inertialSupercharger_a").getValue(), 0.0001f);
        ship.getVelocity().set(0f, 0f);
        listener.advance(0.016f);

        assertNull(projectileSpeed.getPercentStatMod("exiledSector_inertialSupercharger_a"));
    }

    @Test
    void withoutLostSectorTheAugmentedProjectileSpeedNeverApplies() {
        enableLostSector(false);
        ShipAPI ship = augmentedInertialShip();
        InertialSuperchargerListener listener = new InertialSuperchargerListener(ship);

        ship.getVelocity().set(150f, 0f);
        listener.advance(0.016f);

        assertTrue(ship.getMutableStats().getProjectileSpeedMult().getPercentMods().isEmpty());
    }
}
