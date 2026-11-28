package exiledsector.charts.effect;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.compat.FirstFailureLog;
import exiledsector.skills.skilleffect.CombatQueries;
import org.apache.log4j.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TimedStrikePluginTest {

    private static final float INTERVAL = 5f;

    private CombatEngineAPI engine;
    private ShipAPI target;

    @BeforeEach
    void setUp() {
        engine = mock(CombatEngineAPI.class);
        when(engine.isInCampaign()).thenReturn(true);
        target = strikableShip();
        when(engine.getShips()).thenReturn(List.of(target));
    }

    @Test
    void strikesOncePerIntervalAndCarriesTheOvershootIntoTheNextCountdown() {
        CountingStrikes plugin = initialised(new CountingStrikes(true));

        plugin.advance(INTERVAL - 1f, List.of());
        assertEquals(0, plugin.struck.size());
        plugin.advance(2f, List.of());
        assertEquals(1, plugin.struck.size());
        plugin.advance(INTERVAL - 1f, List.of());
        assertEquals(2, plugin.struck.size());
        assertSame(target, plugin.struck.get(0));
    }

    @Test
    void nothingCountsDownWhilePausedOrOnceCombatIsOver() {
        CountingStrikes plugin = initialised(new CountingStrikes(true));

        when(engine.isPaused()).thenReturn(true);
        plugin.advance(INTERVAL * 3f, List.of());
        when(engine.isPaused()).thenReturn(false);
        when(engine.isCombatOver()).thenReturn(true);
        plugin.advance(INTERVAL * 3f, List.of());
        when(engine.isCombatOver()).thenReturn(false);
        plugin.advance(0f, List.of());

        assertEquals(0, plugin.struck.size());
        plugin.advance(INTERVAL, List.of());
        assertEquals(1, plugin.struck.size());
    }

    @Test
    void strikesStayOffOutsideACampaignBattleOrWhenTheBattleDoesNotActivateThem() {
        when(engine.isSimulation()).thenReturn(true);
        CountingStrikes inSimulation = initialised(new CountingStrikes(true));
        when(engine.isSimulation()).thenReturn(false);
        CountingStrikes notActivated = initialised(new CountingStrikes(false));

        inSimulation.advance(INTERVAL * 2f, List.of());
        notActivated.advance(INTERVAL * 2f, List.of());

        assertFalse(inSimulation.activated);
        assertFalse(inSimulation.isActive());
        assertFalse(notActivated.isActive());
        assertEquals(0, inSimulation.struck.size() + notActivated.struck.size());
    }

    @Test
    void aFailedStrikeTurnsTheStrikesOffForTheRestOfTheBattle() {
        CountingStrikes plugin = initialised(new CountingStrikes(true));
        plugin.failing = true;

        plugin.advance(INTERVAL, List.of());
        assertFalse(plugin.isActive());
        plugin.failing = false;
        plugin.advance(INTERVAL * 3f, List.of());

        assertEquals(1, plugin.attempts);
        assertEquals(0, plugin.struck.size());
    }

    @Test
    void aFailedSetupLeavesTheStrikesOff() {
        CountingStrikes plugin = new CountingStrikes(true);
        plugin.failingSetup = true;
        plugin.init(engine);

        plugin.advance(INTERVAL * 2f, List.of());

        assertFalse(plugin.isActive());
        assertEquals(0, plugin.attempts);
    }

    @Test
    void anIntervalWithNoTargetStrikesNothing() {
        when(engine.getShips()).thenReturn(List.of());
        CountingStrikes plugin = initialised(new CountingStrikes(true));

        plugin.advance(INTERVAL, List.of());

        assertTrue(plugin.isActive());
        assertEquals(0, plugin.struck.size());
    }

    @Test
    void onlyLiveWholeShipsOutOfPhaseCanBeStruck() {
        ShipAPI fighter = strikableShip();
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI phased = strikableShip();
        when(phased.isPhased()).thenReturn(true);
        ShipAPI wreck = strikableShip();
        when(wreck.isHulk()).thenReturn(true);
        ShipAPI dead = strikableShip();
        when(dead.isAlive()).thenReturn(false);
        ShipAPI module = strikableShip();
        when(module.getParentStation()).thenReturn(target);
        ShipAPI afterimage = strikableShip();
        ShipVariantAPI afterimageVariant = mock(ShipVariantAPI.class);
        when(afterimageVariant.hasTag(CombatQueries.AFTERIMAGE_TAG)).thenReturn(true);
        when(afterimage.getVariant()).thenReturn(afterimageVariant);

        assertTrue(TimedStrikePlugin.isStrikable(target));
        for (ShipAPI spared : List.of(fighter, phased, wreck, dead, module, afterimage)) {
            assertFalse(TimedStrikePlugin.isStrikable(spared));
        }
        assertFalse(TimedStrikePlugin.isStrikable(null));
    }

    @Test
    void theUniformPickDrawsOnlyFromStrikableShipsAndDrawsNothingWithoutOne() {
        ShipAPI wreck = strikableShip();
        when(wreck.isHulk()).thenReturn(true);
        Random random = new Random(4L);
        Random sameSeed = new Random(4L);

        assertSame(target, TimedStrikePlugin.uniformPick(List.of(wreck, target), TimedStrikePlugin::isStrikable, random));
        assertNull(TimedStrikePlugin.uniformPick(List.of(wreck), TimedStrikePlugin::isStrikable, random));
        sameSeed.nextInt(1);
        assertEquals(sameSeed.nextLong(), random.nextLong());
    }

    private CountingStrikes initialised(CountingStrikes plugin) {
        plugin.init(engine);
        return plugin;
    }

    private static ShipAPI strikableShip() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.isAlive()).thenReturn(true);
        when(ship.getLocation()).thenReturn(new Vector2f());
        return ship;
    }

    private static final class CountingStrikes extends TimedStrikePlugin {

        private static final FirstFailureLog FAILURES = FirstFailureLog.warnings(Logger.getLogger(TimedStrikePluginTest.class));

        private final boolean activates;
        private final List<ShipAPI> struck = new ArrayList<>();
        private boolean activated;
        private boolean failing;
        private boolean failingSetup;
        private int attempts;

        private CountingStrikes(boolean activates) {
            super(FAILURES, "setup failed", "strike failed");
            this.activates = activates;
        }

        @Override
        protected boolean activate(CombatEngineAPI engine) {
            activated = true;
            if (failingSetup) {
                throw new IllegalStateException("setup");
            }
            return activates;
        }

        @Override
        protected float strikeIntervalSeconds() {
            return INTERVAL;
        }

        @Override
        protected ShipAPI pickTarget(List<ShipAPI> ships) {
            return ships.stream().filter(TimedStrikePlugin::isStrikable).findFirst().orElse(null);
        }

        @Override
        protected void strike(CombatEngineAPI engine, ShipAPI target) {
            attempts++;
            if (failing) {
                throw new IllegalStateException("strike");
            }
            struck.add(target);
        }
    }
}
