package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.CombatTaskManagerAPI;
import com.fs.starfarer.api.combat.DeployedFleetMemberAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.impl.hullmods.PhaseAnchor;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class NoRetreatListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static ShipAPI ship(boolean retreating) {
        return retreating ? TestShip.ship().retreating().build() : TestShip.create();
    }

    @Test
    void aRetreatingShipTurnsBackToSearchAndDestroy() {
        ShipAPI ship = ship(true);
        CombatEngineAPI engine = game.engine();
        CombatFleetManagerAPI fleetManager = mock(CombatFleetManagerAPI.class);
        CombatTaskManagerAPI taskManager = mock(CombatTaskManagerAPI.class);
        DeployedFleetMemberAPI deployed = mock(DeployedFleetMemberAPI.class);
        when(engine.getFleetManager(0)).thenReturn(fleetManager);
        when(fleetManager.getTaskManager(false)).thenReturn(taskManager);
        when(fleetManager.getDeployedFleetMember(ship)).thenReturn(deployed);

        new NoRetreatListener(ship).advance(0.1f);

        verify(ship).setRetreating(false, false);
        verify(taskManager).orderSearchAndDestroy(deployed, false);
    }

    @Test
    void aShipThatIsNotRetreatingIsLeftAlone() {
        ShipAPI ship = ship(false);

        new NoRetreatListener(ship).advance(0.1f);

        verify(ship, never()).setRetreating(anyBoolean(), anyBoolean());
    }

    @Test
    void aShipDivingOutOfTheBattleWithItsPhaseAnchorIsLetGo() {
        ShipAPI ship = TestShip.ship().retreating().phaseCloak(mock(ShipSystemAPI.class)).build();
        game.combat();
        PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.applyAfterShipCreation(ship, "mod_id", 0f);
        LethalHitArbiter arbiter = ship.getListeners(LethalHitArbiter.class).get(0);
        arbiter.notifyAboutToTakeHullDamage(null, ship, new Vector2f(), ship.getHitpoints() + 1f);

        new NoRetreatListener(ship).advance(0.1f);

        verify(ship, never()).setRetreating(anyBoolean(), anyBoolean());
    }

    @Test
    void aShipDivingOutOfTheBattleWithTheVanillaPhaseAnchorIsLetGo() {
        ShipAPI ship = ship(true);
        PhaseAnchor.PhaseAnchorScript vanillaDive = new PhaseAnchor.PhaseAnchorScript(ship);
        vanillaDive.emergencyDive = true;
        ship.addListener(vanillaDive);

        new NoRetreatListener(ship).advance(0.1f);

        verify(ship, never()).setRetreating(anyBoolean(), anyBoolean());
    }

    @Test
    void withoutAFleetManagerOnlyTheRetreatFlagIsCleared() {
        ShipAPI ship = ship(true);

        game.combat();
        new NoRetreatListener(ship).advance(0.1f);

        verify(ship).setRetreating(false, false);
    }
}
