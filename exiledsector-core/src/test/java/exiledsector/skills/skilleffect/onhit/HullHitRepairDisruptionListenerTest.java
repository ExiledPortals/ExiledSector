package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.impl.combat.RealityDisruptorChargeGlow.RDRepairRateDebuff;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class HullHitRepairDisruptionListenerTest {

    private static ShipAPI ship(int owner) {
        ShipAPI ship = TestShip.ship("ship" + owner).owner(owner).build();
        when(ship.getListeners(RDRepairRateDebuff.class)).thenReturn(List.of());
        return ship;
    }

    private static DamagingProjectileAPI shotFrom(ShipAPI ownerShip) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getShip()).thenReturn(ownerShip);
        DamagingProjectileAPI shot = mock(DamagingProjectileAPI.class);
        when(shot.getWeapon()).thenReturn(weapon);
        return shot;
    }

    private static HullHitRepairDisruptionListener listener(ShipAPI ownerShip, float chancePercent) {
        ownerShip.getMutableStats().getDynamic().getMod(HullHitRepairDisruptionListener.CHANCE_PERCENT_KEY).modifyFlat("test", chancePercent);
        return new HullHitRepairDisruptionListener(ownerShip, new Random(1));
    }

    @Test
    void aHullHitAtFullChanceDoublesTheTargetsRepairTime() {
        ShipAPI ownerShip = ship(0);
        ShipAPI target = ship(1);

        listener(ownerShip, 100f).modifyDamageDealt(shotFrom(ownerShip), target, mock(DamageAPI.class), new Vector2f(), false);

        verify(target).addListener(any(RDRepairRateDebuff.class));
        assertFalse(target.getMutableStats().getCombatWeaponRepairTimeMult().getMultMods().isEmpty());
    }

    @Test
    void shieldHitsAndHitsOnAlliesDoNothing() {
        ShipAPI ownerShip = ship(0);
        ShipAPI enemy = ship(1);
        ShipAPI ally = ship(0);
        HullHitRepairDisruptionListener listener = listener(ownerShip, 100f);

        listener.modifyDamageDealt(shotFrom(ownerShip), enemy, mock(DamageAPI.class), new Vector2f(), true);
        listener.modifyDamageDealt(shotFrom(ownerShip), ally, mock(DamageAPI.class), new Vector2f(), false);

        verify(enemy, never()).addListener(any());
        verify(ally, never()).addListener(any());
    }

    @Test
    void aBeamRollsItsChanceForEachSecondOfContact() {
        DamageAPI beamTick = mock(DamageAPI.class);
        when(beamTick.isDps()).thenReturn(true);
        when(beamTick.getDpsDuration()).thenReturn(0.1f);

        assertEquals(2f, HullHitRepairDisruptionListener.chancePercentFor(beamTick, 20f), 0.0001f);
        assertEquals(20f, HullHitRepairDisruptionListener.chancePercentFor(mock(DamageAPI.class), 20f));
    }
}
