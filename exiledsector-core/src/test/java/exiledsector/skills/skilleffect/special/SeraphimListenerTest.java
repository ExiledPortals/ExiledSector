package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.DealtDamage;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SeraphimListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final String SERAPH_HUNTING_MOD_ID = "exiledSector_seraphim_hunter";

    private static ShipAPI ship(String id, int owner, Map<String, Float> magnitudes) {
        return TestShip.ship(id).owner(owner).dynamic(magnitudes).build();
    }

    private static ApplyDamageResultAPI hit(float armor, float hull) {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getTotalDamageToArmor()).thenReturn(armor);
        when(result.getDamageToHull()).thenReturn(hull);
        return result;
    }

    private static ShipAPI seraphHuntingShip(float hitpoints) {
        ShipAPI ship = ship("hunter", 0, Map.of(SeraphHuntingListener.HEAL_PERCENT_KEY, 10f, SeraphHuntingListener.HEAL_CAP_PERCENT_KEY, 20f,
                SeraphHuntingListener.DAMAGE_BONUS_PERCENT_KEY, 30f, SeraphHuntingListener.FULL_BONUS_DAMAGE_KEY, 1000f));
        float[] currentHitpoints = {hitpoints};
        when(ship.getMaxHitpoints()).thenReturn(1000f);
        when(ship.getHitpoints()).thenAnswer(call -> currentHitpoints[0]);
        Mockito.doAnswer(call -> currentHitpoints[0] = call.getArgument(0)).when(ship).setHitpoints(anyFloat());
        return ship;
    }

    @Test
    void seraphimRepairsAShareOfDamageDealtUpToItsCap() {
        ShipAPI ship = seraphHuntingShip(500f);
        SeraphHuntingListener seraphHunting = new SeraphHuntingListener(ship);
        ShipAPI enemy = ship("enemy", 1, Map.of());

        seraphHunting.onDamageDealt(enemy, hit(400f, 600f));
        assertEquals(600f, ship.getHitpoints(), 0.001f);

        seraphHunting.onDamageDealt(enemy, hit(0f, 5000f));
        assertEquals(700f, ship.getHitpoints(), 0.001f);

        seraphHunting.onDamageDealt(enemy, hit(0f, 5000f));
        assertEquals(700f, ship.getHitpoints(), 0.001f);
    }

    @Test
    void seraphimDamageRampsToItsFullBonusAndThenUnlocksTheZeroFluxBoost() {
        ShipAPI ship = seraphHuntingShip(1000f);
        SeraphHuntingListener seraphHunting = new SeraphHuntingListener(ship);
        ShipAPI enemy = ship("enemy", 1, Map.of());
        MutableShipStatsAPI stats = ship.getMutableStats();

        seraphHunting.onDamageDealt(enemy, hit(250f, 250f));
        assertEquals(15f, stats.getEnergyWeaponDamageMult().getPercentStatMod(SERAPH_HUNTING_MOD_ID).getValue(), 1e-4f);
        assertTrue(stats.getZeroFluxMinimumFluxLevel().getFlatMods().isEmpty());

        seraphHunting.onDamageDealt(enemy, hit(0f, 900f));
        assertEquals(30f, stats.getBallisticWeaponDamageMult().getPercentStatMod(SERAPH_HUNTING_MOD_ID).getValue(), 1e-4f);
        assertEquals(2f, stats.getZeroFluxMinimumFluxLevel().getFlatStatMod(SERAPH_HUNTING_MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void seraphimIgnoresDamageToFriendlyShips() {
        ShipAPI ship = seraphHuntingShip(500f);
        SeraphHuntingListener seraphHunting = new SeraphHuntingListener(ship);

        seraphHunting.onDamageDealt(ship("ally", 0, Map.of()), hit(0f, 1000f));

        assertNull(ship.getMutableStats().getEnergyWeaponDamageMult().getPercentStatMod(SERAPH_HUNTING_MOD_ID));
        assertEquals(500f, ship.getHitpoints(), 0.001f);
    }

    @Test
    void seraphimIgnoresHulksAndNeutralWrecks() {
        ShipAPI ship = seraphHuntingShip(500f);
        SeraphHuntingListener seraphHunting = new SeraphHuntingListener(ship);
        ShipAPI dyingEnemy = ship("dying", 1, Map.of());
        when(dyingEnemy.isHulk()).thenReturn(true);

        seraphHunting.onDamageDealt(dyingEnemy, hit(0f, 2000f));
        seraphHunting.onDamageDealt(ship("wreck", Misc.OWNER_NEUTRAL, Map.of()), hit(0f, 2000f));

        assertNull(ship.getMutableStats().getEnergyWeaponDamageMult().getPercentStatMod(SERAPH_HUNTING_MOD_ID));
        assertEquals(500f, ship.getHitpoints(), 0.001f);
    }

    private record CombatRouting(CombatListenerManagerAPI listenerManager, List<Object> engineListeners) {

        DealtDamage router() {
            return (DealtDamage) engineListeners.get(0);
        }
    }

    private CombatRouting combatRouting(GameState state) {
        CombatListenerManagerAPI listenerManager = game.combat().listeners();
        List<Object> engineListeners = new ArrayList<>();
        Mockito.doAnswer(call -> engineListeners.add(call.getArgument(0))).when(listenerManager).addListener(Mockito.any());
        when(listenerManager.getListeners(DealtDamage.class))
                .thenAnswer(call -> engineListeners.stream().map(DealtDamage.class::cast).toList());
        game.settings();
        game.global().when(Global::getCurrentState).thenReturn(state);
        return new CombatRouting(listenerManager, engineListeners);
    }

    @Test
    void theEngineWideRouterSendsEachHitToTheShipThatDealtItIncludingItsDrones() {
        CombatRouting routing = combatRouting(GameState.COMBAT);
        ShipAPI hunter = seraphHuntingShip(500f);
        new SeraphHuntingListener(hunter);
        ShipAPI enemy = ship("enemy", 1, Map.of());
        ShipAPI drone = ship("drone", 0, Map.of());
        DealtDamage.creditDroneTo(drone, hunter);

        routing.router().reportDamageApplied(ship("bystander", 0, Map.of()), enemy, hit(0f, 1000f));
        assertEquals(500f, hunter.getHitpoints(), 0.001f);

        routing.router().reportDamageApplied(hunter, enemy, hit(0f, 1000f));
        routing.router().reportDamageApplied(drone, enemy, hit(0f, 500f));
        assertEquals(650f, hunter.getHitpoints(), 0.001f);
    }

    @Test
    void shipsBuiltOutsideCombatAreNotRegistered() {
        CombatRouting routing = combatRouting(GameState.CAMPAIGN);
        new SeraphHuntingListener(seraphHuntingShip(500f));

        verify(routing.listenerManager(), never()).addListener(Mockito.any());
    }
}
