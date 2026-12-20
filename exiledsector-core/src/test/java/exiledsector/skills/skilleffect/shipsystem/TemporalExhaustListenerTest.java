package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI.ShipEngineAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import exiledsector.skills.skilleffect.weapon.RiftExplosions;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class TemporalExhaustListenerTest {

    private static final String MOD_ID = "exiledSector_temporalExhaust_tempest";

    private CombatEngineAPI engine;
    private MissileAPI rift;
    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private ShipAPI ship;
    private ShipSystemAPI system;

    @BeforeEach
    void setUp() {
        rift = mock(MissileAPI.class, RETURNS_DEEP_STUBS);
        engine = game.engine();
        when(engine.spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any())).thenReturn(rift);

        ship = TestShip.ship("tempest")
                .dynamic(TemporalExhaustListener.TIMEFLOW_PERCENT_KEY, 20f).build();
        when(ship.getFacing()).thenReturn(90f);
        system = mock(ShipSystemAPI.class);
        when(ship.getSystem()).thenReturn(system);
        ShipEngineAPI shipEngine = mock(ShipEngineAPI.class);
        when(shipEngine.getLocation()).thenReturn(new Vector2f(0f, -100f));
        ShipEngineControllerAPI engineController = mock(ShipEngineControllerAPI.class);
        when(engineController.getShipEngines()).thenReturn(List.of(shipEngine));
        when(ship.getEngineController()).thenReturn(engineController);
    }

    private TemporalExhaustListener listener() {
        Random random = mock(Random.class);
        when(random.nextFloat()).thenReturn(0.5f);
        return new TemporalExhaustListener(ship, random);
    }

    private void activateSystem(TemporalExhaustListener listener) {
        when(system.isActive()).thenReturn(true);
        listener.advance(0f);
        when(system.isActive()).thenReturn(false);
    }

    @Test
    void activatingTheSystemGivesTaperingTimeFlowAndATrailOfRiftsBehindTheEngines() {
        TemporalExhaustListener listener = listener();
        listener.advance(0.1f);
        assertTrue(ship.getMutableStats().getTimeMult().getPercentMods().isEmpty());

        activateSystem(listener);
        assertEquals(20f, ship.getMutableStats().getTimeMult().getPercentStatMod(MOD_ID).getValue(), 1e-4f);
        listener.advance(TemporalExhaustListener.TAPER_SECONDS / 2f);
        assertEquals(10f, ship.getMutableStats().getTimeMult().getPercentStatMod(MOD_ID).getValue(), 1e-4f);
        listener.advance(TemporalExhaustListener.TAPER_SECONDS / 2f);
        assertNull(ship.getMutableStats().getTimeMult().getPercentStatMod(MOD_ID));

        ArgumentCaptor<Vector2f> riftPoints = ArgumentCaptor.forClass(Vector2f.class);
        verify(engine, times(TemporalExhaustListener.RIFT_COUNT)).spawnProjectile(eq(ship), eq(null), eq(RiftExplosions.RIFT_MINE_WEAPON_ID),
                riftPoints.capture(), anyFloat(), eq(null));
        for (Vector2f riftPoint : riftPoints.getAllValues()) {
            assertTrue(riftPoint.y < -100f, "rift at " + riftPoint + " is not behind the engine");
        }
        verify(rift.getDamage(), times(TemporalExhaustListener.RIFT_COUNT)).setDamage(TemporalExhaustListener.RIFT_DAMAGE);
    }

    @Test
    void additionalTaperSecondsStretchTheTimeFlowBonusButNotTheRiftTrail() {
        TestShip.setDynamic(ship, TemporalExhaustListener.ADDITIONAL_TAPER_SECONDS_KEY, 2f);
        float taperSeconds = TemporalExhaustListener.TAPER_SECONDS + 2f;
        TemporalExhaustListener listener = listener();

        activateSystem(listener);
        assertEquals(20f, ship.getMutableStats().getTimeMult().getPercentStatMod(MOD_ID).getValue(), 1e-4f);
        listener.advance(taperSeconds / 2f);
        assertEquals(10f, ship.getMutableStats().getTimeMult().getPercentStatMod(MOD_ID).getValue(), 1e-4f);
        listener.advance(TemporalExhaustListener.TAPER_SECONDS - taperSeconds / 2f);
        verify(engine, times(TemporalExhaustListener.RIFT_COUNT)).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());
        assertNotNull(ship.getMutableStats().getTimeMult().getPercentStatMod(MOD_ID));
        listener.advance(taperSeconds - TemporalExhaustListener.TAPER_SECONDS);
        assertNull(ship.getMutableStats().getTimeMult().getPercentStatMod(MOD_ID));
        verify(engine, times(TemporalExhaustListener.RIFT_COUNT)).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());
    }

    @Test
    void itTriggersAtMostOncePerCooldown() {
        TemporalExhaustListener listener = listener();
        activateSystem(listener);
        listener.advance(TemporalExhaustListener.TAPER_SECONDS);

        activateSystem(listener);
        listener.advance(TemporalExhaustListener.TAPER_SECONDS);
        verify(engine, times(TemporalExhaustListener.RIFT_COUNT)).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());

        listener.advance(TemporalExhaustListener.COOLDOWN_SECONDS);
        activateSystem(listener);
        verify(engine, times(TemporalExhaustListener.RIFT_COUNT + 1)).spawnProjectile(any(), any(), anyString(), any(), anyFloat(), any());
    }
}
