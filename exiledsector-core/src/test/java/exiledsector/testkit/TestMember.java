package exiledsector.testkit;

import com.fs.starfarer.api.campaign.BuffManagerAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.RepairTrackerAPI;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class TestMember {

    private final MemberState state = new MemberState();
    private final TestHullSpec hullSpecBuilder = TestHullSpec.hullSpec();
    private ShipHullSpecAPI hullSpec;
    private final TestVariant variantBuilder = TestVariant.variant();
    private ShipVariantAPI variant;
    private MutableShipStatsAPI stats;
    private float cr = 0.7f;

    private TestMember() {
    }

    public static TestMember member() {
        return new TestMember();
    }

    public static TestMember member(String id) {
        return new TestMember().id(id);
    }

    public static FleetMemberAPI create() {
        return member().build();
    }

    public static FleetMemberAPI of(HullSize hullSize) {
        return member().hullSize(hullSize).build();
    }

    public TestMember id(String id) {
        state.id = id;
        return this;
    }

    public TestMember shipName(String shipName) {
        state.shipName = shipName;
        return this;
    }

    public TestMember hullSize(HullSize hullSize) {
        hullSpecBuilder.hullSize(hullSize);
        return this;
    }

    public TestMember hullId(String hullId) {
        hullSpecBuilder.hullId(hullId);
        return this;
    }

    public TestMember hullName(String hullName) {
        hullSpecBuilder.hullName(hullName);
        return this;
    }

    public TestMember hullSpec(ShipHullSpecAPI hullSpec) {
        this.hullSpec = hullSpec;
        return this;
    }

    public TestMember mods(String... hullModIds) {
        variantBuilder.mods(hullModIds);
        return this;
    }

    public TestMember permaMods(String... hullModIds) {
        variantBuilder.permaMods(hullModIds);
        return this;
    }

    public TestMember variantTags(String... variantTags) {
        variantBuilder.tags(variantTags);
        return this;
    }

    public TestMember variant(ShipVariantAPI variant) {
        this.variant = variant;
        return this;
    }

    public TestMember stats(MutableShipStatsAPI stats) {
        this.stats = stats;
        return this;
    }

    public TestMember captain(PersonAPI captain) {
        state.captain = captain;
        return this;
    }

    public TestMember fleetData(FleetDataAPI fleetData) {
        state.fleetData = fleetData;
        return this;
    }

    public TestMember owner(int owner) {
        state.owner = owner;
        return this;
    }

    public TestMember flagship() {
        state.flagship = true;
        return this;
    }

    public TestMember mothballed() {
        state.mothballed = true;
        return this;
    }

    public TestMember fighterWing() {
        state.fighterWing = true;
        return this;
    }

    public TestMember station() {
        state.station = true;
        return this;
    }

    public TestMember civilian() {
        state.civilian = true;
        return this;
    }

    public TestMember deploymentPoints(float deploymentPoints) {
        state.deploymentPoints = deploymentPoints;
        return this;
    }

    public TestMember deployCost(float deployCost) {
        state.deployCost = deployCost;
        return this;
    }

    public TestMember buffManager(BuffManagerAPI buffManager) {
        state.buffManager = buffManager;
        return this;
    }

    public TestMember fleetPoints(int fleetPoints) {
        state.fleetPoints = fleetPoints;
        return this;
    }

    public TestMember cr(float cr) {
        this.cr = cr;
        return this;
    }

    public FleetMemberAPI build() {
        FleetMemberAPI member = mock(FleetMemberAPI.class, TestMocks.settings().defaultAnswer(state));
        ShipHullSpecAPI memberHullSpec = hullSpec != null ? hullSpec : variant != null ? variant.getHullSpec() : hullSpecBuilder.build();
        state.variant = variant != null ? variant : variantBuilder.hullSpec(memberHullSpec).build();
        state.hullSpec = memberHullSpec != null ? memberHullSpec : state.variant.getHullSpec();
        state.stats = stats == null ? statsWithHullBays(state.hullSpec) : stats;
        when(state.stats.getFleetMember()).thenReturn(member);
        when(state.stats.getVariant()).thenAnswer(call -> state.variant);
        state.repairTracker = TestMocks.mock(RepairTrackerAPI.class);
        when(state.repairTracker.getCR()).thenReturn(cr);
        when(state.repairTracker.getBaseCR()).thenReturn(cr);
        return member;
    }

    private static MutableShipStatsAPI statsWithHullBays(ShipHullSpecAPI hullSpec) {
        MutableShipStatsAPI hullStats = TestStats.create();
        hullStats.getNumFighterBays().setBaseValue(hullSpec == null ? 0f : hullSpec.getFighterBays());
        return hullStats;
    }

    private static final class MemberState implements Answer<Object> {

        private String id = "test_member";
        private String shipName = "ISS Test";
        private ShipVariantAPI variant;
        private ShipHullSpecAPI hullSpec;
        private MutableShipStatsAPI stats;
        private RepairTrackerAPI repairTracker;
        private PersonAPI captain;
        private FleetDataAPI fleetData;
        private int owner;
        private boolean flagship;
        private boolean mothballed;
        private boolean fighterWing;
        private boolean station;
        private boolean civilian;
        private float deploymentPoints;
        private float deployCost;
        private BuffManagerAPI buffManager;
        private int fleetPoints;
        private String personalityOverride;

        private int flightDecks() {
            MutableStat bays = stats.getNumFighterBays();
            return bays == null ? hullSpec.getFighterBays() : (int) bays.getModifiedValue();
        }

        @Override
        public Object answer(InvocationOnMock invocation) throws Throwable {
            Object[] arguments = invocation.getArguments();
            switch (invocation.getMethod().getName()) {
                case "getId":
                    return id;
                case "setId":
                    id = (String) arguments[0];
                    return null;
                case "getShipName":
                    return shipName;
                case "setShipName":
                    shipName = (String) arguments[0];
                    return null;
                case "getVariant":
                    return variant;
                case "setVariant":
                    variant = (ShipVariantAPI) arguments[0];
                    hullSpec = variant.getHullSpec();
                    return null;
                case "getHullSpec":
                    return hullSpec;
                case "getHullId":
                    return hullSpec.getHullId();
                case "isFrigate":
                    return hullSpec.getHullSize() == HullSize.FRIGATE;
                case "isDestroyer":
                    return hullSpec.getHullSize() == HullSize.DESTROYER;
                case "isCruiser":
                    return hullSpec.getHullSize() == HullSize.CRUISER;
                case "isCapital":
                    return hullSpec.getHullSize() == HullSize.CAPITAL_SHIP;
                case "getStats":
                    return stats;
                case "getNumFlightDecks":
                    return flightDecks();
                case "getRepairTracker":
                    return repairTracker;
                case "getCaptain":
                    return captain;
                case "setCaptain":
                    captain = (PersonAPI) arguments[0];
                    return null;
                case "getFleetData":
                    return fleetData;
                case "getOwner":
                    return owner;
                case "setOwner":
                    owner = (Integer) arguments[0];
                    return null;
                case "isFlagship":
                    return flagship;
                case "setFlagship":
                    flagship = (Boolean) arguments[0];
                    return null;
                case "isMothballed":
                    return mothballed;
                case "isFighterWing":
                    return fighterWing;
                case "isStation":
                    return station;
                case "isCivilian":
                    return civilian;
                case "getDeploymentPointsCost":
                case "getUnmodifiedDeploymentPointsCost":
                    return deploymentPoints;
                case "getDeployCost":
                    return deployCost;
                case "getBuffManager":
                    return buffManager;
                case "getFleetPointCost":
                    return fleetPoints;
                case "getPersonalityOverride":
                    return personalityOverride;
                case "setPersonalityOverride":
                    personalityOverride = (String) arguments[0];
                    return null;
                default:
                    return RETURNS_DEFAULTS.answer(invocation);
            }
        }
    }
}
