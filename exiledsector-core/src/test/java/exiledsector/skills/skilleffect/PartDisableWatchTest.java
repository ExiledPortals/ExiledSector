package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI.ShipEngineAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PartDisableWatchTest {

    private static WeaponAPI weapon(boolean disabled) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.isDisabled()).thenReturn(disabled);
        return weapon;
    }

    private static ShipEngineAPI engine(boolean disabled) {
        ShipEngineAPI engine = mock(ShipEngineAPI.class);
        when(engine.isDisabled()).thenReturn(disabled);
        return engine;
    }

    private static ShipAPI ship(int owner, List<WeaponAPI> weapons, List<ShipEngineAPI> engines) {
        ShipAPI ship = CombatTestShips.ship().owner(owner).alive().build();
        when(ship.getAllWeapons()).thenReturn(weapons);
        ShipEngineControllerAPI engineController = mock(ShipEngineControllerAPI.class);
        when(engineController.getShipEngines()).thenReturn(engines);
        when(ship.getEngineController()).thenReturn(engineController);
        return ship;
    }

    private static PartDisableWatch.Reaction reactionOn(ShipAPI disabler) {
        PartDisableWatch.Reaction reaction = mock(PartDisableWatch.Reaction.class);
        when(disabler.getListeners(PartDisableWatch.Reaction.class)).thenReturn(List.of(reaction));
        return reaction;
    }

    private static ApplyDamageResultAPI hullHit() {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getDamageToHull()).thenReturn(100f);
        return result;
    }

    @Test
    void aShipHasADisabledPartWhenAnyWeaponOrEngineIsDisabled() {
        assertTrue(PartDisableWatch.hasDisabledPart(ship(1, List.of(weapon(false)), List.of(engine(true)))));
        assertTrue(PartDisableWatch.hasDisabledPart(ship(1, List.of(weapon(false), weapon(true)), List.of())));
        assertFalse(PartDisableWatch.hasDisabledPart(ship(1, List.of(weapon(false)), List.of(engine(false)))));
        assertFalse(PartDisableWatch.hasDisabledPart(CombatTestShips.ship().build()));
    }

    @Test
    void aNewlyDisabledPartIsCreditedOnceToTheHostileAttacker() {
        WeaponAPI weapon = weapon(false);
        ShipAPI enemy = ship(1, List.of(weapon), List.of());
        ShipAPI attacker = ship(0, List.of(), List.of());
        PartDisableWatch.Reaction reaction = reactionOn(attacker);
        PartDisableWatch watch = new PartDisableWatch(enemy);

        watch.reportDamageApplied(attacker, enemy, hullHit());
        verify(reaction, never()).onEnemyPartDisabled(enemy);

        when(weapon.isDisabled()).thenReturn(true);
        watch.reportDamageApplied(attacker, enemy, hullHit());
        watch.reportDamageApplied(attacker, enemy, hullHit());
        verify(reaction, times(1)).onEnemyPartDisabled(enemy);
    }

    @Test
    void aDisableRightAfterAnotherPartWasRepairedStillCounts() {
        WeaponAPI first = weapon(true);
        WeaponAPI second = weapon(false);
        ShipAPI enemy = ship(1, List.of(first, second), List.of());
        ShipAPI attacker = ship(0, List.of(), List.of());
        PartDisableWatch.Reaction reaction = reactionOn(attacker);
        PartDisableWatch watch = new PartDisableWatch(enemy);

        when(first.isDisabled()).thenReturn(false);
        when(second.isDisabled()).thenReturn(true);
        watch.reportDamageApplied(attacker, enemy, hullHit());

        verify(reaction).onEnemyPartDisabled(enemy);
    }

    @Test
    void aPartDisabledBeforeTheHitIsNotCreditedToTheAttacker() {
        WeaponAPI weapon = weapon(false);
        ShipAPI enemy = ship(1, List.of(weapon), List.of());
        ShipAPI attacker = ship(0, List.of(), List.of());
        PartDisableWatch.Reaction reaction = reactionOn(attacker);
        PartDisableWatch watch = new PartDisableWatch(enemy);

        when(weapon.isDisabled()).thenReturn(true);
        watch.modifyDamageTaken(attacker, enemy, null, null, false);
        watch.reportDamageApplied(attacker, enemy, hullHit());

        verify(reaction, never()).onEnemyPartDisabled(enemy);
    }

    @Test
    void aPartDisabledByTheHitItselfIsCreditedToTheAttacker() {
        WeaponAPI weapon = weapon(false);
        ShipAPI enemy = ship(1, List.of(weapon), List.of());
        ShipAPI attacker = ship(0, List.of(), List.of());
        PartDisableWatch.Reaction reaction = reactionOn(attacker);
        PartDisableWatch watch = new PartDisableWatch(enemy);

        watch.modifyDamageTaken(attacker, enemy, null, null, false);
        when(weapon.isDisabled()).thenReturn(true);
        watch.reportDamageApplied(attacker, enemy, hullHit());

        verify(reaction).onEnemyPartDisabled(enemy);
    }

    @Test
    void shieldHitsDoNotScanForDisabledParts() {
        WeaponAPI weapon = weapon(false);
        ShipAPI enemy = ship(1, List.of(weapon), List.of());
        ShipAPI attacker = ship(0, List.of(), List.of());
        PartDisableWatch.Reaction reaction = reactionOn(attacker);
        PartDisableWatch watch = new PartDisableWatch(enemy);

        when(weapon.isDisabled()).thenReturn(true);
        watch.reportDamageApplied(attacker, enemy, mock(ApplyDamageResultAPI.class));

        verify(reaction, never()).onEnemyPartDisabled(enemy);
    }

    @Test
    void reportedDisablesNotifyTheDisablersReactions() {
        ShipAPI enemy = ship(1, List.of(weapon(true)), List.of());
        ShipAPI attacker = ship(0, List.of(), List.of());
        PartDisableWatch.Reaction reaction = reactionOn(attacker);

        PartDisableWatch.reportDisabledBy(attacker, enemy);

        verify(reaction).onEnemyPartDisabled(enemy);
    }
}
