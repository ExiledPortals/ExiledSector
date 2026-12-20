package exiledsector.testkit;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class TestShip {

    private final ShipState state = new ShipState();
    private MutableShipStatsAPI stats;
    private ShipVariantAPI variant;
    private final TestVariant variantBuilder = TestVariant.variant();
    private FleetMemberAPI fleetMember;
    private FluxTrackerAPI fluxTracker;
    private final Map<String, Float> dynamicValues = new HashMap<>();
    private final Map<Function<MutableShipStatsAPI, MutableStat>, Float> statBases = new HashMap<>();

    private TestShip() {
    }

    public static TestShip ship() {
        return new TestShip();
    }

    public static TestShip ship(String id) {
        return new TestShip().id(id);
    }

    public static TestShip frigate() {
        return ship().hullSize(HullSize.FRIGATE);
    }

    public static TestShip destroyer() {
        return ship().hullSize(HullSize.DESTROYER);
    }

    public static TestShip cruiser() {
        return ship().hullSize(HullSize.CRUISER);
    }

    public static TestShip capital() {
        return ship().hullSize(HullSize.CAPITAL_SHIP);
    }

    public static TestShip fighter() {
        TestShip fighter = ship().hullSize(HullSize.FIGHTER);
        fighter.state.fighter = true;
        return fighter;
    }

    public static ShipAPI create() {
        return ship().build();
    }

    public static ShipAPI withDynamic(String key, float value) {
        return ship().dynamic(key, value).build();
    }

    public static void setDynamic(ShipAPI ship, String key, float value) {
        ship.getMutableStats().getDynamic().getMod(key).modifyFlat("test", value);
    }

    public TestShip id(String id) {
        state.id = id;
        return this;
    }

    public TestShip name(String name) {
        state.name = name;
        return this;
    }

    public TestShip owner(int owner) {
        state.owner = owner;
        state.originalOwner = owner;
        return this;
    }

    public TestShip enemy() {
        return owner(1);
    }

    public TestShip dead() {
        state.alive = false;
        return this;
    }

    public TestShip hulk() {
        state.alive = false;
        state.hulk = true;
        return this;
    }

    public TestShip retreating() {
        state.retreating = true;
        return this;
    }

    public TestShip at(float x, float y) {
        state.location.set(x, y);
        return this;
    }

    public TestShip at(Vector2f location) {
        state.location = location;
        return this;
    }

    public TestShip velocity(float x, float y) {
        state.velocity.set(x, y);
        return this;
    }

    public TestShip facing(float facing) {
        state.facing = facing;
        return this;
    }

    public TestShip collisionRadius(float collisionRadius) {
        state.collisionRadius = collisionRadius;
        return this;
    }

    public TestShip hullSize(HullSize hullSize) {
        state.hullSize = hullSize;
        variantBuilder.hullSize(hullSize);
        return this;
    }

    public TestShip hullId(String hullId) {
        variantBuilder.hullId(hullId);
        return this;
    }

    public TestShip mods(String... hullModIds) {
        variantBuilder.mods(hullModIds);
        return this;
    }

    public TestShip variant(ShipVariantAPI variant) {
        this.variant = variant;
        state.hullSize = variant.getHullSize() == null ? state.hullSize : variant.getHullSize();
        return this;
    }

    public TestShip stats(MutableShipStatsAPI stats) {
        this.stats = stats;
        return this;
    }

    public TestShip dynamic(String key, float value) {
        dynamicValues.put(key, value);
        return this;
    }

    public TestShip dynamic(Map<String, Float> valuesByKey) {
        dynamicValues.putAll(valuesByKey);
        return this;
    }

    public TestShip stat(Function<MutableShipStatsAPI, MutableStat> stat, float baseValue) {
        statBases.put(stat, baseValue);
        return this;
    }

    public TestShip hitpoints(float hitpoints, float maxHitpoints) {
        state.hitpoints = hitpoints;
        state.maxHitpoints = maxHitpoints;
        return this;
    }

    public TestShip hullLevel(float hullLevel) {
        return hitpoints(hullLevel * state.maxHitpoints, state.maxHitpoints);
    }

    public TestShip flux(float currentFlux, float maxFlux) {
        fluxTracker = TestMocks.mock(FluxTrackerAPI.class);
        when(fluxTracker.getCurrFlux()).thenReturn(currentFlux);
        when(fluxTracker.getMaxFlux()).thenReturn(maxFlux);
        when(fluxTracker.getFluxLevel()).thenReturn(maxFlux <= 0f ? 0f : currentFlux / maxFlux);
        return this;
    }

    public TestShip fluxTracker(FluxTrackerAPI fluxTracker) {
        this.fluxTracker = fluxTracker;
        return this;
    }

    public TestShip shield(ShieldAPI shield) {
        state.shield = shield;
        return this;
    }

    public TestShip shield() {
        return shield(TestMocks.mock(ShieldAPI.class));
    }

    public TestShip system() {
        return system(TestMocks.mock(ShipSystemAPI.class));
    }

    public TestShip system(ShipSystemAPI system) {
        state.system = system;
        return this;
    }

    public TestShip phaseCloak(ShipSystemAPI phaseCloak) {
        state.phaseCloak = phaseCloak;
        return this;
    }

    public TestShip phased() {
        state.phased = true;
        return this;
    }

    public TestShip captain(PersonAPI captain) {
        state.captain = captain;
        return this;
    }

    public TestShip member(FleetMemberAPI fleetMember) {
        this.fleetMember = fleetMember;
        if (variant == null && fleetMember.getVariant() != null) {
            variant(fleetMember.getVariant());
        }
        return this;
    }

    public TestShip currentCR(float currentCR) {
        state.currentCR = currentCR;
        return this;
    }

    public TestShip parentStation(ShipAPI parentStation) {
        state.parentStation = parentStation;
        state.stationModule = parentStation != null;
        return this;
    }

    public TestShip modules(ShipAPI... childModules) {
        state.childModules.addAll(List.of(childModules));
        return this;
    }

    public TestShip station() {
        state.station = true;
        return this;
    }

    public TestShip target(ShipAPI shipTarget) {
        state.shipTarget = shipTarget;
        return this;
    }

    public ShipAPI build() {
        ShipAPI ship = mock(ShipAPI.class, TestMocks.settings().defaultAnswer(state));
        state.stats = stats == null ? TestStats.create() : stats;
        state.variant = variant == null ? variantBuilder.build() : variant;
        state.fleetMember = fleetMember;
        state.fluxTracker = fluxTracker == null ? TestMocks.mock(FluxTrackerAPI.class) : fluxTracker;
        state.engineController = TestMocks.mock(ShipEngineControllerAPI.class);
        when(state.stats.getEntity()).thenReturn(ship);
        when(state.stats.getVariant()).thenReturn(state.variant);
        when(state.stats.getFleetMember()).thenReturn(fleetMember);
        dynamicValues.forEach((key, value) -> setDynamic(ship, key, value));
        statBases.forEach((stat, baseValue) -> stat.apply(state.stats).setBaseValue(baseValue));
        return ship;
    }

    private static final class ShipState implements Answer<Object> {

        private MutableShipStatsAPI stats;
        private ShipVariantAPI variant;
        private FleetMemberAPI fleetMember;
        private FluxTrackerAPI fluxTracker;
        private ShipEngineControllerAPI engineController;
        private String id = "test_ship";
        private String name = "Test Ship";
        private int owner;
        private int originalOwner;
        private boolean alive = true;
        private boolean hulk;
        private boolean retreating;
        private boolean fighter;
        private boolean phased;
        private boolean station;
        private boolean stationModule;
        private HullSize hullSize = HullSize.FRIGATE;
        private Vector2f location = new Vector2f();
        private final Vector2f velocity = new Vector2f();
        private float facing;
        private float collisionRadius = 50f;
        private float hitpoints = 1000f;
        private float maxHitpoints = 1000f;
        private float currentCR = 0.7f;
        private ShieldAPI shield;
        private ShipSystemAPI system;
        private ShipSystemAPI phaseCloak;
        private PersonAPI captain;
        private ShipAPI parentStation;
        private ShipAPI shipTarget;
        private final List<ShipAPI> childModules = new ArrayList<>();
        private final Map<String, Object> customData = new HashMap<>();
        private final TestListeners listeners = new TestListeners();

        @Override
        public Object answer(InvocationOnMock invocation) throws Throwable {
            Object[] arguments = invocation.getArguments();
            switch (invocation.getMethod().getName()) {
                case "getMutableStats":
                    return stats;
                case "getVariant":
                    return variant;
                case "getHullSpec":
                    return variant.getHullSpec();
                case "getHullSize":
                    return hullSize;
                case "isFrigate":
                    return hullSize == HullSize.FRIGATE;
                case "isDestroyer":
                    return hullSize == HullSize.DESTROYER;
                case "isCruiser":
                    return hullSize == HullSize.CRUISER;
                case "isCapital":
                    return hullSize == HullSize.CAPITAL_SHIP;
                case "isFighter":
                    return fighter;
                case "getFleetMember":
                    return fleetMember;
                case "getFleetMemberId":
                    return fleetMember == null ? null : fleetMember.getId();
                case "getFluxTracker":
                    return fluxTracker;
                case "getEngineController":
                    return engineController;
                case "getId":
                    return id;
                case "getName":
                    return name;
                case "getOwner":
                    return owner;
                case "setOwner":
                    owner = (Integer) arguments[0];
                    return null;
                case "getOriginalOwner":
                    return originalOwner;
                case "isAlive":
                    return alive;
                case "isHulk":
                    return hulk;
                case "isRetreating":
                    return retreating;
                case "isPhased":
                    return phased;
                case "isStation":
                    return station;
                case "isStationModule":
                    return stationModule;
                case "getParentStation":
                    return parentStation;
                case "getChildModulesCopy":
                    return new ArrayList<>(childModules);
                case "getLocation":
                    return location;
                case "getVelocity":
                    return velocity;
                case "getFacing":
                    return facing;
                case "setFacing":
                    facing = (Float) arguments[0];
                    return null;
                case "getCollisionRadius":
                    return collisionRadius;
                case "setCollisionRadius":
                    collisionRadius = (Float) arguments[0];
                    return null;
                case "getHitpoints":
                    return hitpoints;
                case "setHitpoints":
                    hitpoints = (Float) arguments[0];
                    return null;
                case "getMaxHitpoints":
                    return maxHitpoints;
                case "getHullLevel":
                    return maxHitpoints <= 0f ? 0f : hitpoints / maxHitpoints;
                case "getCurrentCR":
                    return currentCR;
                case "setCurrentCR":
                    currentCR = (Float) arguments[0];
                    return null;
                case "getShield":
                    return shield;
                case "getSystem":
                    return system;
                case "getPhaseCloak":
                    return phaseCloak;
                case "getCaptain":
                    return captain;
                case "getShipTarget":
                    return shipTarget;
                case "setShipTarget":
                    shipTarget = (ShipAPI) arguments[0];
                    return null;
                case "getCustomData":
                    return customData;
                case "setCustomData":
                    customData.put((String) arguments[0], arguments[1]);
                    return null;
                case "removeCustomData":
                    customData.remove((String) arguments[0]);
                    return null;
                case "getListenerManager":
                    return listeners.manager();
                default:
                    return listeners.handles(invocation.getMethod().getName()) ? listeners.answer(invocation) : RETURNS_DEFAULTS.answer(invocation);
            }
        }
    }
}
