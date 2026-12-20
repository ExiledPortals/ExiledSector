package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CollisionGridAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.plugins.MagicFakeBeamPlugin;
import org.magiclib.util.MagicFakeBeam;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class LionsGazeListenerTest {

    private final List<ShipAPI> ships = new ArrayList<>();
    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private MockedStatic<MagicFakeBeam> fakeBeamMock;
    private MockedStatic<MagicFakeBeamPlugin> fakeBeamPluginMock;
    private CombatEngineAPI engine;

    @BeforeEach
    void setUp() {
        engine = game.engine();
        CollisionGridAPI shipGrid = mock(CollisionGridAPI.class);
        when(engine.getShipGrid()).thenReturn(shipGrid);
        when(shipGrid.getCheckIterator(any(), anyFloat(), anyFloat())).thenAnswer(invocation -> new ArrayList<Object>(ships).iterator());
        fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
        fakeBeamPluginMock = Mockito.mockStatic(MagicFakeBeamPlugin.class);
    }

    @AfterEach
    void tearDown() {
        fakeBeamPluginMock.close();
        fakeBeamMock.close();
    }

    private static ShipAPI shipAt(float x, int owner) {
        return TestShip.ship().at(new Vector2f(x, 0f)).owner(owner).build();
    }

    private static BeamAPI beamFrom(WeaponAPI weapon) {
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWeapon()).thenReturn(weapon);
        return beam;
    }

    private static WeaponAPI simulatedWeapon() {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getRange()).thenReturn(1000f);
        when(weapon.getDerivedStats()).thenReturn(mock(WeaponAPI.DerivedWeaponStatsAPI.class));
        return weapon;
    }

    private static DamageAPI tick(boolean forceHardFlux) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(100f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);
        when(damage.isForceHardFlux()).thenReturn(forceHardFlux);
        when(damage.getModifier()).thenReturn(new MutableStat(1f));
        return damage;
    }

    private FluxTrackerAPI splitTargetFlux(ShipAPI splitTarget, float before, float after, boolean[] flagDuringHit) {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        when(splitTarget.getFluxTracker()).thenReturn(flux);
        float[] current = {before};
        when(flux.getCurrFlux()).thenAnswer(invocation -> current[0]);
        when(flux.getHardFlux()).thenReturn(20f);
        doAnswer(invocation -> {
            flagDuringHit[0] = LionsGazeListener.isApplyingSimulatedHit();
            current[0] = after;
            return null;
        }).when(engine).applyDamage(any(), any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        return flux;
    }

    @Test
    void aSimulatedSplitHitTurnsTheStatedShareOfTheShieldFluxItAddedIntoHardFluxAfterTheEngineFinishes() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        firing.getMutableStats().getDynamic().getMod(BeamHardFluxListener.HARD_FLUX_PERCENT_KEY).modifyFlat("test", 50f);
        ShipAPI primary = shipAt(100f, 1);
        ShipAPI splitTarget = shipAt(200f, 1);
        ships.addAll(List.of(firing, primary, splitTarget));
        boolean[] flagDuringHit = {false};
        FluxTrackerAPI flux = splitTargetFlux(splitTarget, 100f, 150f, flagDuringHit);

        new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), primary, tick(false), new Vector2f(100f, 0f), true);

        assertTrue(flagDuringHit[0]);
        assertFalse(LionsGazeListener.isApplyingSimulatedHit());
        verify(flux).setHardFlux(45f);
    }

    @Test
    void aBeamReusesItsSplitTargetsBrieflyAndSearchesAgainWhenOneDies() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI primary = shipAt(100f, 1);
        ShipAPI splitTarget = shipAt(200f, 1);
        ships.addAll(List.of(firing, primary, splitTarget));
        splitTargetFlux(splitTarget, 100f, 100f, new boolean[1]);
        CollisionGridAPI shipGrid = engine.getShipGrid();
        LionsGazeListener listener = new LionsGazeListener(firing);
        BeamAPI beam = beamFrom(simulatedWeapon());

        when(engine.getTotalElapsedTime(false)).thenReturn(1f, 1.1f);
        listener.modifyDamageDealt(beam, primary, tick(true), new Vector2f(100f, 0f), true);
        listener.modifyDamageDealt(beam, primary, tick(true), new Vector2f(100f, 0f), true);
        verify(shipGrid, times(1)).getCheckIterator(any(), anyFloat(), anyFloat());

        when(splitTarget.isAlive()).thenReturn(false);
        listener.modifyDamageDealt(beam, primary, tick(true), new Vector2f(100f, 0f), true);
        verify(shipGrid, times(2)).getCheckIterator(any(), anyFloat(), anyFloat());
    }

    @Test
    void aSimulatedSplitHitThatIsAlreadyHardFluxIsNotConvertedAgain() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        firing.getMutableStats().getDynamic().getMod(BeamHardFluxListener.HARD_FLUX_PERCENT_KEY).modifyFlat("test", 50f);
        ShipAPI primary = shipAt(100f, 1);
        ShipAPI splitTarget = shipAt(200f, 1);
        ships.addAll(List.of(firing, primary, splitTarget));
        FluxTrackerAPI flux = splitTargetFlux(splitTarget, 100f, 150f, new boolean[1]);

        new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), primary, tick(true), new Vector2f(100f, 0f), true);

        verify(flux, never()).setHardFlux(anyFloat());
    }

    @Test
    void fightersAreNeverChosenAsSplitTargets() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI primary = shipAt(100f, 1);
        ShipAPI fighter = shipAt(120f, 1);
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI splitTarget = shipAt(300f, 1);
        ships.addAll(List.of(firing, primary, fighter, splitTarget));
        splitTargetFlux(splitTarget, 100f, 150f, new boolean[1]);

        new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), primary, tick(false), new Vector2f(100f, 0f), true);

        verify(engine).applyDamage(any(), eq(splitTarget), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        verify(engine, never()).applyDamage(any(), eq(fighter), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void aBeamHittingAFighterAWreckOrAnAlliedShipDoesNotSplit() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI fighter = shipAt(100f, 1);
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI wreck = shipAt(100f, 1);
        when(wreck.isHulk()).thenReturn(true);
        ShipAPI ally = shipAt(100f, 0);
        ShipAPI enemy = shipAt(200f, 1);
        ships.addAll(List.of(firing, fighter, wreck, ally, enemy));
        splitTargetFlux(enemy, 100f, 150f, new boolean[1]);
        LionsGazeListener listener = new LionsGazeListener(firing);

        for (ShipAPI hit : List.of(fighter, wreck, ally)) {
            DamageAPI damage = tick(false);
            assertNull(listener.modifyDamageDealt(beamFrom(simulatedWeapon()), hit, damage, new Vector2f(100f, 0f), true));
            assertEquals(1f, damage.getModifier().getModifiedValue());
        }
        verify(engine, never()).applyDamage(any(), any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void aBeamHittingAModularShipSkipsItsSiblingModulesAndParentButNotOtherShips() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 3f);
        ShipAPI parent = shipAt(150f, 1);
        ShipAPI primaryModule = shipAt(100f, 1);
        when(primaryModule.getParentStation()).thenReturn(parent);
        ShipAPI siblingModule = shipAt(120f, 1);
        when(siblingModule.getParentStation()).thenReturn(parent);
        ShipAPI otherShip = shipAt(300f, 1);
        ships.addAll(List.of(firing, parent, primaryModule, siblingModule, otherShip));
        splitTargetFlux(otherShip, 100f, 150f, new boolean[1]);

        new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), primaryModule, tick(false), new Vector2f(100f, 0f), true);

        verify(engine).applyDamage(any(), eq(otherShip), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        verify(engine, never()).applyDamage(any(), eq(parent), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        verify(engine, never()).applyDamage(any(), eq(siblingModule), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void aBeamHittingAStationStillSplitsToItsModules() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI station = shipAt(100f, 1);
        when(station.isStation()).thenReturn(true);
        ShipAPI module = shipAt(200f, 1);
        when(module.getParentStation()).thenReturn(station);
        ships.addAll(List.of(firing, station, module));
        splitTargetFlux(module, 100f, 150f, new boolean[1]);

        new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), station, tick(false), new Vector2f(100f, 0f), true);

        verify(engine).applyDamage(any(), eq(module), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void aBeamWithOnlyFightersNearbyDoesNotSplit() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI primary = shipAt(100f, 1);
        ShipAPI fighter = shipAt(120f, 1);
        when(fighter.isFighter()).thenReturn(true);
        ships.addAll(List.of(firing, primary, fighter));
        DamageAPI damage = tick(false);

        assertNull(new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), primary, damage, new Vector2f(100f, 0f), true));

        assertEquals(1f, damage.getModifier().getModifiedValue());
        verify(engine, never()).applyDamage(any(), any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void theNearestEnemyIsSplitToOnceEvenWhenTheGridListsItInSeveralCells() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI primary = shipAt(100f, 1);
        ShipAPI farTarget = shipAt(450f, 1);
        ShipAPI nearTarget = shipAt(200f, 1);
        ships.addAll(List.of(firing, primary, farTarget, nearTarget, nearTarget));
        splitTargetFlux(nearTarget, 100f, 150f, new boolean[1]);
        DamageAPI damage = tick(false);

        new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), primary, damage, new Vector2f(100f, 0f), true);

        verify(engine).applyDamage(any(), eq(nearTarget), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        verify(engine, never()).applyDamage(any(), eq(farTarget), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        assertEquals(0.5f, damage.getModifier().getModifiedValue(), 1e-6f);
    }

    @Test
    void aFullDamageSplitHitsAtTheBeamsFullDamageAndLeavesThePrimaryHitWhole() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.FULL_DAMAGE_TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI primary = shipAt(100f, 1);
        ShipAPI splitTarget = shipAt(200f, 1);
        ships.addAll(List.of(firing, primary, splitTarget));
        splitTargetFlux(splitTarget, 100f, 150f, new boolean[1]);
        DamageAPI damage = tick(false);

        assertNull(new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), primary, damage, new Vector2f(100f, 0f), true));

        assertEquals(1f, damage.getModifier().getModifiedValue(), 1e-6f);
        verify(engine).applyDamage(any(), eq(splitTarget), any(), eq(100f), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void fullDamageSplitsTakeTheNearestTargetsWhileSharedSplitsDivideTheRest() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.FULL_DAMAGE_TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI primary = shipAt(100f, 1);
        ShipAPI nearTarget = shipAt(200f, 1);
        ShipAPI farTarget = shipAt(300f, 1);
        ships.addAll(List.of(firing, primary, farTarget, nearTarget));
        splitTargetFlux(nearTarget, 100f, 100f, new boolean[1]);
        splitTargetFlux(farTarget, 100f, 100f, new boolean[1]);
        DamageAPI damage = tick(true);

        new LionsGazeListener(firing).modifyDamageDealt(beamFrom(simulatedWeapon()), primary, damage, new Vector2f(100f, 0f), true);

        assertEquals(0.5f, damage.getModifier().getModifiedValue(), 1e-6f);
        verify(engine).applyDamage(any(), eq(nearTarget), any(), eq(100f), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        verify(engine).applyDamage(any(), eq(farTarget), any(), eq(50f), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void aBeamHitThatNoLongerSplitsStopsThatWeaponsDronesFromAddingDamageOnTopOfTheFullPrimaryHit() {
        ShipAPI firing = shipAt(0f, 0);
        firing.getMutableStats().getDynamic().getMod(LionsGazeListener.TARGETS_KEY).modifyFlat("test", 1f);
        ShipAPI primary = shipAt(100f, 1);
        ships.addAll(List.of(firing, primary));
        WeaponAPI weapon = simulatedWeapon();
        DamageAPI damage = tick(false);

        try (MockedConstruction<LionsGazeDrones> constructed = Mockito.mockConstruction(LionsGazeDrones.class)) {
            LionsGazeListener listener = new LionsGazeListener(firing);
            assertNull(listener.modifyDamageDealt(beamFrom(weapon), primary, damage, new Vector2f(100f, 0f), true));
            assertNull(listener.modifyDamageDealt(beamFrom(weapon), mock(CombatEntityAPI.class), damage, new Vector2f(100f, 0f), true));

            verify(constructed.constructed().get(0), Mockito.times(2)).claim(any(BeamAPI.class), eq(List.of()));
        }
        assertEquals(1f, damage.getModifier().getModifiedValue(), 1e-6f);
    }
}
