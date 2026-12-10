package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CollisionGridAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.Answers;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BeamReflectionListenerTest {

    private final List<ShipAPI> ships = new ArrayList<>();
    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private MockedStatic<WeaponDroneFactory> factory;
    private final WeaponAPI weapon = mock(WeaponAPI.class);

    @BeforeEach
    void setUp() {
        CollisionGridAPI shipGrid = mock(CollisionGridAPI.class);
        when(game.engine().getShipGrid()).thenReturn(shipGrid);
        when(shipGrid.getCheckIterator(any(), anyFloat(), anyFloat())).thenAnswer(invocation -> new ArrayList<Object>(ships).iterator());
        when(weapon.getRange()).thenReturn(1000f);
        factory = Mockito.mockStatic(WeaponDroneFactory.class, Mockito.CALLS_REAL_METHODS);
        factory.when(() -> WeaponDroneFactory.supportsBeam(weapon)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        factory.close();
    }

    private static ShipAPI shipAt(float x, int owner) {
        return TestShip.ship().at(new Vector2f(x, 0f)).owner(owner).build();
    }

    private static ShipAPI reflectingShipAt(float x) {
        ShipAPI ship = shipAt(x, 0);
        ship.getMutableStats().getDynamic().getMod(BeamReflectionListener.REFLECTION_KEY).modifyFlat("test", 1f);
        return ship;
    }

    private BeamAPI beamFiredBy(ShipAPI source) {
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWeapon()).thenReturn(weapon);
        when(beam.getSource()).thenReturn(source);
        return beam;
    }

    @Test
    void aBeamHitOnArmorIsReflectedAtSeventyPercentLessDamageToTheNearestEnemyThatDidNotFireIt() {
        ShipAPI reflecting = reflectingShipAt(0f);
        ShipAPI firing = shipAt(100f, 1);
        ShipAPI nearOther = shipAt(250f, 1);
        ShipAPI farOther = shipAt(400f, 1);
        ships.addAll(List.of(reflecting, firing, farOther, nearOther));
        BeamAPI beam = beamFiredBy(firing);
        Vector2f impact = new Vector2f(50f, 0f);

        try (MockedConstruction<LionsGazeDrones> constructed = Mockito.mockConstruction(LionsGazeDrones.class)) {
            assertNull(new BeamReflectionListener(reflecting).modifyDamageTaken(beam, reflecting, mock(DamageAPI.class), impact, false));

            LionsGazeDrones drones = constructed.constructed().get(0);
            verify(drones).claim(beam, List.of(nearOther));
            verify(drones).refresh(eq(weapon), eq(reflecting), eq(nearOther), eq(impact), Mockito.floatThat(share -> Math.abs(share - 0.3f) < 1e-6f));
        }
    }

    @Test
    void beamHitsOnShieldsAreNotReflected() {
        ShipAPI reflecting = reflectingShipAt(0f);
        ShipAPI firing = shipAt(100f, 1);
        ships.addAll(List.of(reflecting, firing, shipAt(250f, 1)));
        BeamAPI beam = beamFiredBy(firing);

        try (MockedConstruction<LionsGazeDrones> constructed = Mockito.mockConstruction(LionsGazeDrones.class)) {
            new BeamReflectionListener(reflecting).modifyDamageTaken(beam, reflecting, mock(DamageAPI.class), new Vector2f(50f, 0f), true);

            LionsGazeDrones drones = constructed.constructed().get(0);
            verify(drones).claim(beam, List.of());
            verify(drones, never()).refresh(any(), any(), any(), any(), anyFloat());
        }
    }

    @Test
    void beamsFiredByWeaponDronesAreNotReflectedSoTwoReflectingShipsCannotBounceABeamForever() {
        ShipAPI reflecting = reflectingShipAt(0f);
        String droneHullId = WeaponDroneFactory.hullId();
        ShipAPI drone = mock(ShipAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(drone.getHullSpec().getHullId()).thenReturn(droneHullId);
        ships.addAll(List.of(reflecting, shipAt(250f, 1)));
        BeamAPI beam = beamFiredBy(drone);

        try (MockedConstruction<LionsGazeDrones> constructed = Mockito.mockConstruction(LionsGazeDrones.class)) {
            new BeamReflectionListener(reflecting).modifyDamageTaken(beam, reflecting, mock(DamageAPI.class), new Vector2f(50f, 0f), false);

            verify(constructed.constructed().get(0), never()).refresh(any(), any(), any(), any(), anyFloat());
        }
    }
}
