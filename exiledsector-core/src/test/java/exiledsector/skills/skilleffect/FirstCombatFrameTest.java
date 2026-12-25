package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import exiledsector.skills.skilleffect.ShipDestructionWatch.DestroyedShip;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.skills.skilleffect.damage.EmpOnlyHits;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FirstCombatFrameTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private CombatEngineAPI startCombat() {
        game.combat().listeners();
        return game.engine();
    }

    private static void advanceOneFrame(ShipAPI ship) {
        for (AdvanceableListener listener : ship.getListeners(AdvanceableListener.class)) {
            listener.advance(0.1f);
        }
    }

    private static ApplyDamageResultAPI hullHit(float hullDamage) {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getDamageToHull()).thenReturn(hullDamage);
        return result;
    }

    @Test
    void aDamageReceiverBuiltBeforeCombatWasLiveHearsItsShipsHitsFromTheFirstCombatFrame() {
        ShipAPI dealer = TestShip.create();
        List<Float> heard = new ArrayList<>();
        DealtDamage.onHullDamage(dealer, (target, damage) -> heard.add(damage));
        CombatEngineAPI engine = startCombat();

        advanceOneFrame(dealer);
        advanceOneFrame(dealer);
        engine.getListenerManager().getListeners(DealtDamage.class).get(0).reportDamageApplied(dealer, TestShip.create(), hullHit(40f));

        assertEquals(List.of(40f), heard);
        assertTrue(dealer.getListeners(AdvanceableListener.class).isEmpty());
    }

    @Test
    void aDestructionSubscriberBuiltBeforeCombatWasLiveJoinsTheWatchOnceOnTheFirstCombatFrame() {
        ShipAPI watcher = TestShip.create();
        boolean[] victimAlive = {true};
        ShipAPI victim = mock(ShipAPI.class);
        when(victim.getOwner()).thenReturn(1);
        when(victim.isAlive()).thenAnswer(invocation -> victimAlive[0]);
        when(victim.isHulk()).thenAnswer(invocation -> !victimAlive[0]);
        List<ShipAPI> reportedWrecks = new ArrayList<>();
        ShipDestructionWatch.subscribe(new ShipDestructionWatch.Subscriber() {
            @Override
            public ShipAPI watchingShip() {
                return watcher;
            }

            @Override
            public void onShipsDestroyed(List<DestroyedShip> destroyedShips) {
                destroyedShips.forEach(destroyed -> reportedWrecks.add(destroyed.wreck()));
            }
        });
        game.combat().add(watcher, victim);
        CombatEngineAPI engine = startCombat();

        advanceOneFrame(watcher);
        advanceOneFrame(watcher);
        ShipDestructionWatch watch = assertInstanceOf(ShipDestructionWatch.class, engine.getCustomData().get(ShipDestructionWatch.CUSTOM_DATA_KEY));
        watch.advance(ShipDestructionWatch.CHECK_INTERVAL_SECONDS, List.of());
        victimAlive[0] = false;
        watch.advance(ShipDestructionWatch.CHECK_INTERVAL_SECONDS, List.of());

        assertEquals(List.of(victim), reportedWrecks);
    }

    @Test
    void anEmpDealerBuiltBeforeCombatWasLiveIsWatchedFromTheFirstCombatFrame() {
        ShipAPI dealer = TestShip.create();
        EmpOnlyHits.register(dealer);
        CombatEngineAPI engine = startCombat();

        advanceOneFrame(dealer);

        assertTrue(engine.getListenerManager().getListeners(EmpOnlyHits.class).get(0).landsArcsOf(dealer));
    }

    @Test
    void aReceiverBuiltInLiveCombatJoinsAtOnceWithoutWaitingForAFrame() {
        startCombat();
        ShipAPI dealer = TestShip.create();
        List<Float> heard = new ArrayList<>();
        DealtDamage.onHullDamage(dealer, (target, damage) -> heard.add(damage));

        game.engine().getListenerManager().getListeners(DealtDamage.class).get(0).reportDamageApplied(dealer, TestShip.create(), hullHit(25f));

        assertEquals(List.of(25f), heard);
        assertTrue(dealer.getListeners(AdvanceableListener.class).isEmpty());
    }
}
