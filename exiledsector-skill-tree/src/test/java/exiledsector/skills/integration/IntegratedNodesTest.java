package exiledsector.skills.integration;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.schematic.DeintegrationSchematic;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.allocation.AllocatedSkillEffects;
import exiledsector.skills.HullSizeSkillEffect;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeRenames;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTypeEffect;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntegratedNodesTest {

    private static final SkillTypeEffect NORMAL_HULL = new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f);
    private static final SkillTypeEffect INTEGRATED_HULL = new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 20f);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SkillNode notable;
    private SkillNode plain;

    private void useCostMode(String option) {
        game.luna().set(IntegrationCostSetting.FIELD_ID, option);
        IntegrationCostSetting.reloadSettings();
    }

    @BeforeEach
    void setUp() {
        notable = node("bulkheads_1", type("bulkheads", SkillTier.NOTABLE)
                .effects(List.of(NORMAL_HULL))
                .integratedEffects(new IntegratedEffects(List.of(INTEGRATED_HULL),
                        List.of(new HullSizeSkillEffect(DefenseSkillEffect.ARMOR_FLAT, 0f, 0f, 50f, 100f)), List.of()))
                .build());
        plain = node("hull_1", type("hull", SkillTier.SMALL).effects(List.of(NORMAL_HULL)).build());
    }

    private ShipSkillData withNotable() {
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, notable, 1);
        ShipTrees.allocate(data, plain, 1);
        return data;
    }

    @Test
    void anIntegratedNodeUsesItsIntegratedEffectsInsteadOfItsNormalOnes() {
        ShipSkillData data = withNotable();
        AllocatedNode allocated = new AllocatedNode(notable, notable.getType());
        assertEquals(List.of(NORMAL_HULL), AllocatedSkillEffects.treeEffects(data, allocated, HullSize.CRUISER));

        data.integrate(notable.getId());

        assertEquals(List.of(INTEGRATED_HULL, new SkillTypeEffect(DefenseSkillEffect.ARMOR_FLAT, 50f)),
                AllocatedSkillEffects.treeEffects(data, allocated, HullSize.CRUISER));
        assertEquals(List.of(INTEGRATED_HULL), AllocatedSkillEffects.treeEffects(data, allocated, HullSize.FRIGATE));
    }

    @Test
    void onlyAnAllocatedIntegrableNodeThatIsNotYetIntegratedCanBeIntegrated() {
        ShipSkillData data = new ShipSkillData();
        assertFalse(IntegratedNodes.canIntegrate(data, notable));

        ShipTrees.allocate(data, notable, 1);
        ShipTrees.allocate(data, plain, 1);
        assertTrue(IntegratedNodes.canIntegrate(data, notable));
        assertFalse(IntegratedNodes.canIntegrate(data, plain));

        data.integrate(notable.getId());
        assertFalse(IntegratedNodes.canIntegrate(data, notable));
    }

    @Test
    void unallocatingAnIntegratedNodeKeepsItsIntegrationAndItStillCounts() {
        ShipSkillData data = withNotable();
        assertEquals(1, IntegratedNodes.nextCost(data));

        data.integrate(notable.getId());
        ShipTrees.deallocate(data, notable);

        assertTrue(data.isIntegrated(notable.getId()));
        assertEquals(2, IntegratedNodes.nextCost(data));
        assertFalse(data.isBlank());
    }

    @Test
    void exponentialIsTheDefaultAndDoublesEachIntegrationsCost() {
        assertEquals(IntegrationCostSetting.Mode.EXPONENTIAL, IntegrationCostSetting.parse(IntegrationCostSetting.DEFAULT));
        ShipSkillData data = new ShipSkillData();
        int[] expectedCosts = {1, 2, 4, 8, 16};
        for (int index = 0; index < expectedCosts.length; index++) {
            assertEquals(expectedCosts[index], IntegratedNodes.nextCost(data));
            data.integrate("node_" + index);
        }
    }

    @Test
    void additiveCostsOneMoreStoryPointPerIntegration() {
        useCostMode(IntegrationCostSetting.ADDITIVE);
        ShipSkillData data = new ShipSkillData();
        int[] expectedCosts = {1, 2, 3, 4};
        for (int index = 0; index < expectedCosts.length; index++) {
            assertEquals(expectedCosts[index], IntegratedNodes.nextCost(data));
            data.integrate("node_" + index);
        }
    }

    @Test
    void staticCostsTwoStoryPointsPerIntegration() {
        useCostMode(IntegrationCostSetting.STATIC);
        ShipSkillData data = new ShipSkillData();
        for (int index = 0; index < 4; index++) {
            assertEquals(2, IntegratedNodes.nextCost(data));
            data.integrate("node_" + index);
        }
    }

    @Test
    void refundsTheMostExpensiveIntegrationsFirst() {
        assertEquals(0, IntegratedNodes.costOfLast(3, 0));
        assertEquals(4, IntegratedNodes.costOfLast(3, 1));
        assertEquals(6, IntegratedNodes.costOfLast(3, 2));
        assertEquals(7, IntegratedNodes.costOfLast(3, 3));

        useCostMode(IntegrationCostSetting.ADDITIVE);
        assertEquals(3, IntegratedNodes.costOfLast(3, 1));
        assertEquals(6, IntegratedNodes.costOfLast(3, 3));

        useCostMode(IntegrationCostSetting.STATIC);
        assertEquals(4, IntegratedNodes.costOfLast(3, 2));
        assertEquals(6, IntegratedNodes.costOfLast(3, 3));
    }

    @Test
    void refundsTheStoryPointsSpentEvenAfterTheCostModeChanges() {
        useCostMode(IntegrationCostSetting.STATIC);
        ShipSkillData data = new ShipSkillData();
        for (String nodeId : List.of("a_1", "b_1", "c_1", "d_1", "e_1", "f_1")) {
            data.integrate(nodeId, IntegratedNodes.nextCost(data));
        }

        useCostMode(IntegrationCostSetting.EXPONENTIAL);

        assertEquals(12, DeintegrationSchematic.refundFor(data));
        assertEquals(2, IntegratedNodes.refundFor(data, Set.of("c_1")));
    }

    @Test
    void integrationsFromBeforeCostsWereRecordedAreRefundedAtTodaysPrices() {
        ShipSkillData data = new ShipSkillData();
        data.integrate("old_1");
        data.integrate("old_2");
        data.integrate("new_1", 5);

        assertEquals(1 + 2 + 5, IntegratedNodes.refundFor(data, data.getIntegratedNodeIds()));
        assertEquals(2, IntegratedNodes.refundFor(data, Set.of("old_1")));
        assertEquals(5, IntegratedNodes.refundFor(data, Set.of("new_1")));
    }

    @Test
    void forgettingOrClearingIntegrationsDropsTheirRecordedCost() {
        ShipSkillData data = new ShipSkillData();
        data.integrate("a_1", 4);
        data.integrate("b_1", 8);

        data.forgetIntegration("a_1");
        ShipSkillData copy = data.fullCopy();
        data.clearIntegrations();

        assertNull(data.storyPointsSpentIntegrating("b_1"));
        assertNull(copy.storyPointsSpentIntegrating("a_1"));
        assertEquals(8, copy.storyPointsSpentIntegrating("b_1"));
    }

    @Test
    void readsEachModeFromItsSettingValue() {
        assertEquals(IntegrationCostSetting.Mode.ADDITIVE, IntegrationCostSetting.parse("Additive"));
        assertEquals(IntegrationCostSetting.Mode.STATIC, IntegrationCostSetting.parse(" static "));
        assertEquals(IntegrationCostSetting.Mode.EXPONENTIAL, IntegrationCostSetting.parse(null));
        assertEquals(IntegrationCostSetting.Mode.EXPONENTIAL, IntegrationCostSetting.parse("unknown"));
    }

    @Test
    void forgetsIntegrationsWhoseNodeIsGoneOrNoLongerIntegrable() {
        ShipSkillData data = withNotable();
        data.integrate(notable.getId());
        data.integrate(plain.getId());
        data.integrate("removed_1");

        int refund = IntegratedNodes.forgetInapplicable(data, Map.of(notable.getId(), notable, plain.getId(), plain));

        assertEquals(6, refund);
        assertEquals(Set.of(notable.getId()), data.getIntegratedNodeIds());
    }

    @Test
    void renamingANodeKeepsItIntegrated() {
        ShipSkillData data = withNotable();
        data.integrate(notable.getId());

        assertTrue(ShipTreeRenames.renameNode(data, notable.getId(), "bulkheads_2"));

        assertEquals(Set.of("bulkheads_2"), data.getIntegratedNodeIds());
    }

    @Test
    void replacingANodeKeepsItIntegrated() {
        ShipSkillData data = withNotable();
        data.integrate(notable.getId());

        assertTrue(ShipTreeRenames.replaceNode(data, notable.getId(), "bulkheads_2"));

        assertEquals(Set.of("bulkheads_2"), data.getIntegratedNodeIds());
    }

    @Test
    void aPlanningCopyShowsTheShipsIntegrations() {
        ShipSkillData data = withNotable();
        data.integrate(notable.getId());

        ShipSkillData plan = ShipTrees.planningCopy(data);
        plan.integrate(plain.getId());

        assertTrue(plan.isIntegrated(notable.getId()));
        assertEquals(Set.of(notable.getId()), data.getIntegratedNodeIds());
    }
}
