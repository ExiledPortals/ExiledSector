package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.testkit.RecordedKitMocks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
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
    void launchParksTheDroneBeyondTheFarSideAndHoldsFireWhileTheShellCrosses() {
        launchThroughTheHitShip();
        drone.advance(FRAME);

        assertEquals(110f, droneLocation.x, 0.01f);
        assertEquals(0f, droneLocation.y, 0.01f);
        assertEquals(new Vector2f(), droneShip.getVelocity());
        verify(weapon, never()).setForceFireOneFrame(anyBoolean());
        assertFalse(drone.isReady());
    }

    @Test
    void onceTheShellHasCrossedItFiresDeviatedAwayFromTheHitShip() {
        launchThroughTheHitShip();

        drone.advance(0.25f);

        ArgumentCaptor<Float> facing = ArgumentCaptor.forClass(Float.class);
        verify(weapon).setFacing(facing.capture());
        assertTrue(facing.getValue() >= 0f && facing.getValue() <= PierceDrone.MAX_DEVIATION_DEGREES);
        verify(weapon).setForceFireOneFrame(true);
        verify(droneShip).setShipTarget(null);
        assertFalse(drone.isReady());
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

    @Test
    void itLooksForItsShotsOnlyAroundItsFiringPointAndHandsBackAShotSpanningTwoGridCellsOnce() {
        launchThroughTheHitShip();
        drone.advance(0.25f);
        DamagingProjectileAPI own = projectileFrom(weapon);
        projectiles.addAll(List.of(own, own));
        when(weapon.getChargeLevel()).thenReturn(1f);

        drone.advance(FRAME);

        float searchWidth = 2f * (SingleShotDrone.SHOT_SEARCH_MARGIN + 1000f * FRAME * SingleShotDrone.SHOT_SEARCH_FRAMES);
        verify(objectGrid).getCheckIterator(Mockito.eq(new Vector2f(110f, 0f)), Mockito.eq(searchWidth), Mockito.eq(searchWidth));
        verify(engine, never()).getProjectiles();
        verify(own).setSource(firingShip);
        verify(engine, never()).removeEntity(own);
    }

    @Test
    void removingADroneMidCrossingTakesItOutOfThePool() {
        launchThroughTheHitShip();

        drone.remove();

        verify(engine).removeEntity(droneShip);
        verify(pool).forget(drone);
        assertFalse(drone.isReady());
        assertFalse(drone.isInPlay());
    }
}
