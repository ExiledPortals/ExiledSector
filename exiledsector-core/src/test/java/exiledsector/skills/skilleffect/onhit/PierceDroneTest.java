package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PierceDroneTest extends SingleShotDroneFixture {

    private ShipAPI hitShip;
    private PierceDrones pool;
    private PierceDrone drone;

    @BeforeEach
    void setUp() {
        when(weaponSpec.getWeaponId()).thenReturn("ballistic_gun");
        when(droneStats.getBallisticWeaponRangeBonus()).thenReturn(rangeBonus);
        hitShip = mock(ShipAPI.class);
        when(hitShip.getLocation()).thenReturn(new Vector2f());
        when(hitShip.getCollisionRadius()).thenReturn(100f);
        when(engine.isEntityInPlay(hitShip)).thenReturn(true);
        pool = mock(PierceDrones.class);
        when(pool.firingShip()).thenReturn(firingShip);
        drone = new PierceDrone(droneShip, pool);
    }

    private void launchThroughTheHitShip() {
        drone.launch(hitShip, new Vector2f(-100f, 0f), 0f, 600f, 2);
    }

    @Test
    void itMarksItsOwnShotsPiercedHandsThemBackAndRearms() {
        launchThroughTheHitShip();
        drone.advance(0.25f);
        DamagingProjectileAPI own = projectileFrom(weapon);
        DamagingProjectileAPI other = projectileFrom(mock(WeaponAPI.class));
        projectiles.addAll(List.of(own, other));
        when(weapon.getChargeLevel()).thenReturn(1f);

        drone.advance(FRAME);

        assertTrue(BallisticPierceListener.isPierced(own));
        assertEquals(2, BallisticPierceListener.piercesOf(own));
        verify(own).setSource(firingShip);
        assertFalse(BallisticPierceListener.isPierced(other));
        assertTrue(drone.isReady());
        verify(weapon).setRemainingCooldownTo(0f);
    }
}
