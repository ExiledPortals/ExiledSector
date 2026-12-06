package exiledsector.testkit;

import com.fs.starfarer.api.combat.CollisionGridAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

public final class TestCombat {

    private final EngineState state = new EngineState();
    private final CombatEngineAPI engine = mock(CombatEngineAPI.class, withSettings().defaultAnswer(state));
    private TestListeners listeners;

    TestCombat() {
    }

    public CombatEngineAPI engine() {
        return engine;
    }

    public List<ShipAPI> ships() {
        return state.ships;
    }

    public TestCombat add(ShipAPI... ships) {
        state.ships.addAll(Arrays.asList(ships));
        return this;
    }

    public TestCombat elapsed(float totalElapsedSeconds) {
        state.totalElapsedTime = totalElapsedSeconds;
        return this;
    }

    public TestCombat advance(float seconds) {
        state.totalElapsedTime += seconds;
        return this;
    }

    public TestCombat paused() {
        state.paused = true;
        return this;
    }

    public TestCombat simulation() {
        state.simulation = true;
        return this;
    }

    public TestCombat inCampaign() {
        state.inCampaign = true;
        return this;
    }

    public TestCombat playerShip(ShipAPI playerShip) {
        state.playerShip = playerShip;
        return this;
    }

    public CombatListenerManagerAPI listeners() {
        if (listeners == null) {
            listeners = new TestListeners();
            state.listeners = listeners.manager();
        }
        return listeners.manager();
    }

    public CollisionGridAPI shipGrid() {
        return shipGridOver(state.ships);
    }

    public CollisionGridAPI shipGridOver(List<?> gridShips) {
        CollisionGridAPI shipGrid = gridOver(gridShips);
        when(engine.getShipGrid()).thenReturn(shipGrid);
        return shipGrid;
    }

    public CollisionGridAPI allObjectGridOver(List<?> gridObjects) {
        CollisionGridAPI allObjectGrid = gridOver(gridObjects);
        when(engine.getAllObjectGrid()).thenReturn(allObjectGrid);
        return allObjectGrid;
    }

    public CollisionGridAPI asteroidGridOver(List<?> gridAsteroids) {
        CollisionGridAPI asteroidGrid = gridOver(gridAsteroids);
        when(engine.getAsteroidGrid()).thenReturn(asteroidGrid);
        return asteroidGrid;
    }

    public CollisionGridAPI missileGridOver(List<?> gridMissiles) {
        CollisionGridAPI missileGrid = gridOver(gridMissiles);
        when(engine.getMissileGrid()).thenReturn(missileGrid);
        return missileGrid;
    }

    private static CollisionGridAPI gridOver(List<?> entities) {
        CollisionGridAPI grid = mock(CollisionGridAPI.class);
        when(grid.getCheckIterator(any(), anyFloat(), anyFloat())).thenAnswer(call -> new ArrayList<Object>(entities).iterator());
        return grid;
    }

    private static final class EngineState implements Answer<Object> {

        private final List<ShipAPI> ships = new ArrayList<>();
        private final Map<String, Object> customData = new HashMap<>();
        private float totalElapsedTime;
        private boolean paused;
        private boolean simulation;
        private boolean inCampaign;
        private ShipAPI playerShip;
        private CombatListenerManagerAPI listeners;

        @Override
        public Object answer(InvocationOnMock invocation) throws Throwable {
            Object[] arguments = invocation.getArguments();
            switch (invocation.getMethod().getName()) {
                case "getShips":
                    return ships;
                case "isEntityInPlay":
                    return ships.contains(arguments[0]);
                case "getCustomData":
                    return customData;
                case "getTotalElapsedTime":
                    return totalElapsedTime;
                case "isPaused":
                    return paused;
                case "isSimulation":
                    return simulation;
                case "isInCampaign":
                    return inCampaign;
                case "getPlayerShip":
                    return playerShip;
                case "getListenerManager":
                    return listeners;
                default:
                    return RETURNS_DEFAULTS.answer(invocation);
            }
        }
    }
}
