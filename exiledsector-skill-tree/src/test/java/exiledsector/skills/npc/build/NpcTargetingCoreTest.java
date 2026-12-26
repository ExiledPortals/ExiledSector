package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.npc.ship.NpcWeaponShare.WingShares;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcTargetingCoreTest {

    private static final String ROOT = "root";
    private static final String DEDICATED_CORE = "dedicated_core";
    private static final String UNIFIED_CORE = "unified_core";
    private static final String INTEGRATED_UNIT = "integrated_unit";
    private static final String SAFETY_OVERRIDES_NODE = "safety_overrides_node";
    private static final ShipProfile FRIGATE = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT)
            .weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final ShipProfile PHASE_FRIGATE = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.PHASE).phaseHull(true)
            .weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final ShipProfile CARRIER_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).fighterBays(3)
            .weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final List<FittedWeapon> TWO_CANNONS = List.of(
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC),
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC));
    private static final NpcWeaponShare GUNS = NpcWeaponShare.of(TWO_CANNONS, WingShares.NONE);
    private static final NpcWeaponShare GUNS_AND_FIGHTERS = NpcWeaponShare.of(TWO_CANNONS, new WingShares(0f, 0f));
    private static final NpcWeaponShare GUNS_AND_BOMBERS = NpcWeaponShare.of(TWO_CANNONS, new WingShares(1f, 0f));
    private static final NpcHullFrame GUNSHIP_FRAME = new NpcHullFrame(false, false, 0, false);
    private static final NpcHullFrame STOCK_SAFETY_OVERRIDES_FRAME = new NpcHullFrame(false, false, 0, true);
    private static final NpcHullFrame CARRIER_FRAME = new NpcHullFrame(true, false, 3, false);
    private static final NpcHullFrame BATTLECARRIER_FRAME = new NpcHullFrame(true, true, 3, false);
    private static final int SEEDS = 10;

    @BeforeEach
    void setUp() {
        SkillTree.register(TestTrees.unregistered(ROOT, registered(type("root_type", SkillTier.ROOT).build())));
    }

    private static String chain(String prefix, int length) {
        String previous = ROOT;
        for (int i = 1; i <= length; i++) {
            String nodeId = prefix + i;
            SkillTree.register(TestTrees.unregistered(nodeId, registered(type(nodeId + "_type", SkillTier.SMALL).build()), previous));
            previous = nodeId;
        }
        return previous;
    }

    private static void goal(String nodeId, String typeId, SkillTier tier, String hullModId, String connectedTo) {
        SkillType.Builder builder = type(typeId, tier);
        if (hullModId != null) {
            builder.exclusiveHullModIds(List.of(hullModId));
        }
        SkillNode node = TestTrees.unregistered(nodeId, registered(builder.build()), connectedTo);
        SkillTree.register(node);
    }

    private static void dedicatedCoreAfter(int smallNodes) {
        goal(DEDICATED_CORE, "dedicated_targeting_core", SkillTier.NOTABLE, null, chain("d", smallNodes));
    }

    private static void unifiedCoreAfter(int smallNodes) {
        goal(UNIFIED_CORE, "unified_targeting_core", SkillTier.NOTABLE, null, chain("u", smallNodes));
    }

    private static void safetyOverridesAfter(int smallNodes, String hullModId) {
        goal(SAFETY_OVERRIDES_NODE, "safety_overrides", SkillTier.KEYSTONE, hullModId, chain("s", smallNodes));
    }

    private static NpcTreeBuild generate(ShipProfile profile, NpcHullFrame hullFrame, NpcWeaponShare weaponShare, int nodeCount, long seed) {
        return generate(profile, hullFrame, weaponShare, NpcHullMods.NONE, NpcFreedOp.NONE, nodeCount, seed);
    }

    private static NpcTreeBuild generate(ShipProfile profile, NpcHullFrame hullFrame, NpcWeaponShare weaponShare, NpcHullMods hullMods,
                                         NpcFreedOp freedOp, int nodeCount, long seed) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(profile, nodeCount).hullMods(hullMods).freedOp(freedOp).build()
                .withFleetBuild(weaponShare, null).withHullFrame(hullFrame);
        return NpcSkillTreeBuilder.generate(request, new Random(seed));
    }

    private static List<String> nodesWithOutcome(NpcTreeBuild build, String outcome) {
        return build.steps().stream()
                .filter(step -> outcome.equals(step.outcome()) || (outcome + NpcBuildStep.FREED_OP_SUFFIX).equals(step.outcome()))
                .map(NpcBuildStep::nodeId).toList();
    }

    @Test
    void aGunshipTakesATargetingCoreWithinHalfItsBudget() {
        dedicatedCoreAfter(2);

        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(FRIGATE, GUNSHIP_FRAME, GUNS, 10, seed);

            assertEquals(List.of(DEDICATED_CORE), nodesWithOutcome(build, NpcBuildStep.TARGETING_CORE), "seed " + seed);
        }
    }

    @Test
    void aTargetingCoreFartherThanHalfTheBudgetIsLeftToTheLaterStages() {
        dedicatedCoreAfter(5);

        NpcTreeBuild shortBudget = generate(FRIGATE, GUNSHIP_FRAME, GUNS, 10, 1L);
        NpcTreeBuild longBudget = generate(FRIGATE, GUNSHIP_FRAME, GUNS, 12, 1L);

        assertEquals(List.of(), nodesWithOutcome(shortBudget, NpcBuildStep.TARGETING_CORE));
        assertEquals(List.of(DEDICATED_CORE), nodesWithOutcome(longBudget, NpcBuildStep.TARGETING_CORE));
    }

    @Test
    void aPhaseShipOnlyTakesATargetingCoreWithinThreeNodes() {
        dedicatedCoreAfter(3);

        NpcTreeBuild fourNodesAway = generate(PHASE_FRIGATE, GUNSHIP_FRAME, GUNS, 20, 1L);

        TestTrees.clear();
        setUp();
        dedicatedCoreAfter(2);
        NpcTreeBuild threeNodesAway = generate(PHASE_FRIGATE, GUNSHIP_FRAME, GUNS, 20, 1L);

        assertEquals(List.of(), nodesWithOutcome(fourNodesAway, NpcBuildStep.TARGETING_CORE));
        assertEquals(List.of(DEDICATED_CORE), nodesWithOutcome(threeNodesAway, NpcBuildStep.TARGETING_CORE));
    }

    @Test
    void aPureCarrierWithNonBomberWingsTakesOnlyTheUnifiedCore() {
        dedicatedCoreAfter(0);
        unifiedCoreAfter(1);

        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(CARRIER_CRUISER, CARRIER_FRAME, GUNS_AND_FIGHTERS, 10, seed);

            assertEquals(List.of(UNIFIED_CORE), nodesWithOutcome(build, NpcBuildStep.TARGETING_CORE), "seed " + seed);
        }
    }

    @Test
    void aPureCarrierFlyingBombersTakesTheUnifiedCore() {
        dedicatedCoreAfter(0);
        unifiedCoreAfter(1);

        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(CARRIER_CRUISER, CARRIER_FRAME, GUNS_AND_BOMBERS, 10, seed);

            assertEquals(List.of(UNIFIED_CORE), nodesWithOutcome(build, NpcBuildStep.TARGETING_CORE), "seed " + seed);
        }
    }

    @Test
    void aBattlecarrierNeverTakesTheOtherCoresEvenWhenTheUnifiedOneIsOutOfReach() {
        dedicatedCoreAfter(0);
        unifiedCoreAfter(8);

        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(CARRIER_CRUISER, BATTLECARRIER_FRAME, GUNS_AND_FIGHTERS, 10, seed);

            assertFalse(build.shipData().isAllocated(DEDICATED_CORE), "seed " + seed);
        }
    }

    @Test
    void aBattlecarrierTakesTheUnifiedCoreOverACloserDedicatedOne() {
        dedicatedCoreAfter(0);
        unifiedCoreAfter(2);

        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(CARRIER_CRUISER, BATTLECARRIER_FRAME, GUNS_AND_FIGHTERS, 10, seed);

            assertEquals(List.of(UNIFIED_CORE), nodesWithOutcome(build, NpcBuildStep.TARGETING_CORE), "seed " + seed);
        }
    }

    @Test
    void aHullWhoseStockVariantsRunSafetyOverridesTakesItWhenInReachAndThenNoTargetingCore() {
        dedicatedCoreAfter(0);
        safetyOverridesAfter(1, null);

        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(FRIGATE, STOCK_SAFETY_OVERRIDES_FRAME, GUNS, 10, seed);

            assertTrue(build.identity().safetyOverrides(), "seed " + seed);
            assertEquals(List.of(SAFETY_OVERRIDES_NODE), nodesWithOutcome(build, NpcBuildStep.SAFETY_OVERRIDES), "seed " + seed);
            assertFalse(build.shipData().isAllocated(DEDICATED_CORE), "seed " + seed);
        }
    }

    @Test
    void safetyOverridesBeyondHalfTheBudgetLeavesANormalBuildThatTakesATargetingCore() {
        dedicatedCoreAfter(0);
        safetyOverridesAfter(6, null);

        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(FRIGATE, STOCK_SAFETY_OVERRIDES_FRAME, GUNS, 10, seed);

            assertFalse(build.identity().safetyOverrides(), "seed " + seed);
            assertFalse(build.shipData().isAllocated(SAFETY_OVERRIDES_NODE), "seed " + seed);
            assertEquals(List.of(DEDICATED_CORE), nodesWithOutcome(build, NpcBuildStep.TARGETING_CORE), "seed " + seed);
        }
    }

    @Test
    void aCarriedTargetingUnitOnAStockSafetyOverridesHullKeepsTheBuildOffSafetyOverrides() {
        goal(INTEGRATED_UNIT, "integrated_targeting_unit", SkillTier.NOTABLE, "targetingunit", ROOT);
        safetyOverridesAfter(0, null);
        NpcHullMods hullMods = new NpcHullMods(Set.of("targetingunit"), Set.of());
        NpcFreedOp freedOp = new NpcFreedOp(1, Map.of("targetingunit", 3), 60);

        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(FRIGATE, STOCK_SAFETY_OVERRIDES_FRAME, GUNS, hullMods, freedOp, 10, seed);

            assertTrue(build.shipData().isAllocated(INTEGRATED_UNIT), "seed " + seed);
            assertFalse(build.identity().safetyOverrides(), "seed " + seed);
            assertFalse(build.shipData().isAllocated(SAFETY_OVERRIDES_NODE), "seed " + seed);
        }
    }

    @Test
    void aCarriedSafetyOverridesOnAShipWithBaysIsRemovedWithoutConverting() {
        safetyOverridesAfter(0, "safetyoverrides");
        NpcHullMods hullMods = new NpcHullMods(Set.of("safetyoverrides"), Set.of());
        NpcFreedOp freedOp = new NpcFreedOp(1, Map.of("safetyoverrides", 3), 60);

        NpcTreeBuild build = generate(CARRIER_CRUISER, CARRIER_FRAME, GUNS_AND_FIGHTERS, hullMods, freedOp, 10, 1L);

        assertTrue(build.steps().stream().anyMatch(step -> (NpcBuildStep.HULLMOD_REMOVED + "safetyoverrides").equals(step.outcome())));
        assertTrue(NpcBuildSimulator.convertedHullModIds(build).isEmpty());
        assertFalse(build.shipData().isAllocated(SAFETY_OVERRIDES_NODE));
        assertFalse(build.identity().safetyOverrides());
    }
}
