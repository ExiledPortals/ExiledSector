package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.HullDamageAboutToBeTakenListener;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.floatThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class DeathExplosionListenerTest {

    private static final String FUEL_DAMAGE_PERCENT_KEY = "exiledSector_explodeOnDeathFuelDamagePercent";
    private static final String AREA_PERCENT_KEY = DeathExplosionListener.AREA_PERCENT_KEY;

    private final List<ShipAPI> ships = new ArrayList<>();

    private final List<Object> gridShips = new ArrayList<>();

    private final List<Object> gridAsteroids = new ArrayList<>();

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private CombatEngineAPI engine;

    @BeforeEach
    void setUp() {
        engine = game.engine();
        when(engine.getShips()).thenReturn(ships);
        game.combat().shipGridOver(gridShips);
        game.combat().asteroidGridOver(gridAsteroids);
    }

    private static ShipAPI ship(float x, float y, Map<String, Float> dynamicValues) {
        return TestShip.ship().dynamic(dynamicValues).at(x, y).build();
    }

    private static <T> T attachedListener(SkillEffect effect, ShipAPI ship, Class<T> type) {
        effect.applyAfterShipCreation(ship, "mod_id", 0f);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(ship, times(2)).addListener(captor.capture());
        return captor.getAllValues().stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    private ShipAPI explodingShip(float fuelCapacity, float fuelDamagePercent) {
        ShipAPI ship = ship(0f, 0f, Map.of(FUEL_DAMAGE_PERCENT_KEY, fuelDamagePercent));
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getFuelCapacity()).thenReturn(fuelCapacity);
        when(ship.getMutableStats().getFleetMember()).thenReturn(member);
        when(ship.getCollisionRadius()).thenReturn(50f);
        when(ship.getHitpoints()).thenReturn(100f);
        return ship;
    }

    @Test
    void aLethalHitDetonatesTheFuelWithDamageFallingOffOverTheBlastRadius() {
        ShipAPI ship = explodingShip(200f, 50f);
        float radius = DeathExplosionListener.blastRadius(50f, 0f);
        ShipAPI near = ship(radius / 2f, 0f, Map.of());
        ShipAPI outside = ship(radius + 100f, 0f, Map.of());
        ShipAPI hulk = ship(radius / 3f, 0f, Map.of());
        when(hulk.isHulk()).thenReturn(true);
        gridShips.addAll(List.of(ship, near, outside, hulk));
        HullDamageAboutToBeTakenListener listener = attachedListener(SpecialSkillEffect.EXPLODE_ON_DEATH, ship,
                HullDamageAboutToBeTakenListener.class);

        assertFalse(listener.notifyAboutToTakeHullDamage(null, ship, new Vector2f(), 150f));

        verify(engine).applyDamage(near, near.getLocation(), 50f, DamageType.HIGH_EXPLOSIVE, 0f, true, false, ship);
        verify(engine, never()).applyDamage(eq(outside), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
        verify(engine, never()).applyDamage(eq(hulk), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
        verify(engine, never()).applyDamage(eq(ship), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
        verify(engine, times(2)).spawnExplosion(any(), any(), any(), anyFloat(), anyFloat());
    }

    @Test
    void anIncreasedAreaWidensTheRadiusByTheSquareRootOfTheAreaGained() {
        float doubledAreaRatio = (float) Math.sqrt(2d);
        assertEquals(doubledAreaRatio, DeathExplosionListener.blastRadius(50f, 100f) / DeathExplosionListener.blastRadius(50f, 0f), 1e-4f);
        assertEquals(doubledAreaRatio, DeathExplosionListener.blastRadius(1000f, 100f) / DeathExplosionListener.blastRadius(1000f, 0f), 1e-4f);
        assertEquals(DeathExplosionListener.blastRadius(1f, 0f), DeathExplosionListener.blastRadius(10f, 0f), 1e-3f);
        assertTrue(DeathExplosionListener.blastRadius(1000f, 0f) > DeathExplosionListener.blastRadius(10f, 0f));
    }

    @Test
    void aWiderBlastStillReachesAlliesFurtherOut() {
        ShipAPI ship = ship(0f, 0f, Map.of(FUEL_DAMAGE_PERCENT_KEY, 50f, AREA_PERCENT_KEY, 100f));
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getFuelCapacity()).thenReturn(200f);
        when(ship.getMutableStats().getFleetMember()).thenReturn(member);
        when(ship.getCollisionRadius()).thenReturn(50f);
        when(ship.getHitpoints()).thenReturn(100f);
        float allyDistance = DeathExplosionListener.blastRadius(50f, 0f) + 100f;
        ShipAPI ally = ship(allyDistance, 0f, Map.of());
        gridShips.addAll(List.of(ship, ally));
        HullDamageAboutToBeTakenListener listener = attachedListener(SpecialSkillEffect.EXPLODE_ON_DEATH, ship,
                HullDamageAboutToBeTakenListener.class);

        listener.notifyAboutToTakeHullDamage(null, ship, new Vector2f(), 150f);

        float radius = DeathExplosionListener.blastRadius(50f, 100f);
        Vector2f allyLocation = ally.getLocation();
        verify(engine).applyDamage(eq(ally), eq(allyLocation), floatThat(dealt -> Math.abs(dealt - 100f * (radius - allyDistance) / radius) < 1e-3f),
                eq(DamageType.HIGH_EXPLOSIVE), eq(0f), eq(true), eq(false), eq(ship));
    }

    @Test
    void theShipOnlyExplodesOnceAndNotOnAHitItSurvives() {
        ShipAPI ship = explodingShip(200f, 50f);
        gridShips.add(ship);
        HullDamageAboutToBeTakenListener listener = attachedListener(SpecialSkillEffect.EXPLODE_ON_DEATH, ship,
                HullDamageAboutToBeTakenListener.class);

        listener.notifyAboutToTakeHullDamage(null, ship, new Vector2f(), 50f);
        verify(engine, never()).spawnExplosion(any(), any(), any(), anyFloat(), anyFloat());

        listener.notifyAboutToTakeHullDamage(null, ship, new Vector2f(), 150f);
        listener.notifyAboutToTakeHullDamage(null, ship, new Vector2f(), 150f);
        verify(engine, times(2)).spawnExplosion(any(), any(), any(), anyFloat(), anyFloat());
    }

    @Test
    void aShipWithoutAFleetMemberExplodesWithoutDamagingAnything() {
        ShipAPI ship = explodingShip(200f, 50f);
        when(ship.getMutableStats().getFleetMember()).thenReturn(null);
        ShipAPI near = ship(150f, 0f, Map.of());
        gridShips.addAll(List.of(ship, near));
        HullDamageAboutToBeTakenListener listener = attachedListener(SpecialSkillEffect.EXPLODE_ON_DEATH, ship,
                HullDamageAboutToBeTakenListener.class);

        listener.notifyAboutToTakeHullDamage(null, ship, new Vector2f(), 150f);

        verify(engine, never()).applyDamage(any(CombatEntityAPI.class), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
        verify(engine, times(2)).spawnExplosion(any(), any(), any(), anyFloat(), anyFloat());
    }
}
