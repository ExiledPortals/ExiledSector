package exiledsector.skills.shiptree;

import exiledsector.skills.npc.record.NpcAiSubsystem;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.tags.SkillTags;
import exiledsector.testkit.TestGame;
import exiledsector.skills.integration.IntegratedEffects;
import exiledsector.skills.integration.IntegratedNodes;
import exiledsector.skills.allocation.RespecPlan;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.placed;
import static exiledsector.skills.TestTrees.small;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiSubsystemNodesTest {

    private static final float INTEGRATION_Y = 950f;
    private static final float RING_RADIUS = 260f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SkillNode root;
    private SkillNode integrationNode;
    private SkillNode top;
    private SkillNode right;
    private SkillNode left;

    @BeforeEach
    void setUp() {
        SkillType integrationType = type(AiSubsystemNodes.INTEGRATION_TYPE_ID, SkillTier.NOTABLE)
                .integratedEffects(new IntegratedEffects(List.of(), List.of(), List.of()))
                .tags(List.of(SkillTags.AI_SUBSYSTEM_INTEGRATION)).build();
        root = node("root_a", type("root_a", SkillTier.ROOT).build());
        integrationNode = placed("ai_subsystem_integration_1", integrationType, 0f, INTEGRATION_Y);
        left = subsystem("left", -RING_RADIUS, 0f);
        top = subsystem("top", 0f, -RING_RADIUS);
        right = subsystem("right", RING_RADIUS, 0f);
    }

    private ShipSkillData rooted() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        return data;
    }

    private static SkillNode subsystem(String name, float offsetX, float offsetY) {
        SkillType subsystemType = type("adaptive_" + name, SkillTier.NOTABLE).tags(List.of(SkillTags.AI_SUBSYSTEM)).build();
        return placed(subsystemType.getId() + "_1", subsystemType, offsetX, INTEGRATION_Y + offsetY);
    }

    @Test
    void indexesTheIntegrationNodeAndItsSubsystemsClockwiseFromTheTop() {
        assertSame(integrationNode, AiSubsystemNodes.integrationNode());
        assertEquals(List.of(top, right, left), AiSubsystemNodes.subsystems());
        assertTrue(AiSubsystemNodes.isAiSubsystemNode(integrationNode));
        assertTrue(AiSubsystemNodes.isAiSubsystemNodeId(top.getId()));
        assertFalse(AiSubsystemNodes.isAiSubsystemNode(small("hull_1")));
    }

    @Test
    void aCrewedShipGetsTheIntegrationNodeOnlyOnceItIsIntegrated() {
        ShipSkillData data = rooted();
        int rootSlots = ShipTrees.usedNodeSlots(data);

        assertFalse(AiSubsystemNodes.sync(data, false));
        assertFalse(data.isAllocated(integrationNode.getId()));
        assertTrue(IntegratedNodes.canIntegrate(data, integrationNode));

        data.integrate(integrationNode.getId());
        assertTrue(AiSubsystemNodes.sync(data, false));
        assertTrue(data.isAllocated(integrationNode.getId()));
        assertTrue(data.isGrantFree(integrationNode.getId()));
        assertEquals(rootSlots, ShipTrees.usedNodeSlots(data));
        assertTrue(AiSubsystemNodes.countsAsIntegration(data));
    }

    @Test
    void anAutomatedShipGetsTheIntegrationNodeFreeWithoutCountingAnIntegration() {
        ShipSkillData data = rooted();
        int rootSlots = ShipTrees.usedNodeSlots(data);
        int costBefore = IntegratedNodes.nextCost(data);

        assertTrue(AiSubsystemNodes.sync(data, true));

        assertTrue(data.isAllocated(integrationNode.getId()));
        assertFalse(AiSubsystemNodes.countsAsIntegration(data));
        assertEquals(costBefore, IntegratedNodes.nextCost(data));
        assertEquals(rootSlots, ShipTrees.usedNodeSlots(data));
        assertFalse(AiSubsystemNodes.sync(data, true));
    }

    @Test
    void selectingASubsystemKeepsOnlyThatOneForFree() {
        ShipSkillData data = rooted();
        int rootSlots = ShipTrees.usedNodeSlots(data);
        AiSubsystemNodes.sync(data, true);

        AiSubsystemNodes.select(data, top);
        AiSubsystemNodes.select(data, right);

        assertSame(right, AiSubsystemNodes.selectedSubsystem(data));
        assertFalse(data.isAllocated(top.getId()));
        assertTrue(data.isGrantFree(right.getId()));
        assertEquals(rootSlots, ShipTrees.usedNodeSlots(data));

        assertTrue(AiSubsystemNodes.release(data));
        assertNull(AiSubsystemNodes.selectedSubsystem(data));
        assertFalse(AiSubsystemNodes.release(data));
    }

    @Test
    void syncDropsExtraPicksAndKeepsTheFirst() {
        ShipSkillData data = rooted();
        AiSubsystemNodes.sync(data, true);
        ShipTrees.allocateGranted(data, top);
        ShipTrees.allocateGranted(data, left);

        assertTrue(AiSubsystemNodes.sync(data, true));

        assertSame(top, AiSubsystemNodes.selectedSubsystem(data));
        assertFalse(data.isAllocated(left.getId()));
    }

    @Test
    void losingTheIntegrationDropsTheIntegrationNodeAndItsPick() {
        ShipSkillData data = rooted();
        data.integrate(integrationNode.getId());
        AiSubsystemNodes.sync(data, false);
        AiSubsystemNodes.select(data, top);

        data.forgetIntegration(integrationNode.getId());

        assertTrue(AiSubsystemNodes.sync(data, false));
        assertFalse(data.isAllocated(integrationNode.getId()));
        assertNull(AiSubsystemNodes.selectedSubsystem(data));
    }

    @Test
    void ungrantedFreeNodeReleaseLeavesTheIntegrationNodeAlone() {
        ShipSkillData data = rooted();
        AiSubsystemNodes.sync(data, true);
        AiSubsystemNodes.select(data, top);

        ShipTrees.releaseUngrantedFreeNodes(data, SkillTree.topology(), null);

        assertTrue(data.isAllocated(integrationNode.getId()));
        assertTrue(data.isAllocated(top.getId()));
    }

    @Test
    void aShipWithoutAStartingRootNeverGetsTheIntegrationNode() {
        ShipSkillData data = new ShipSkillData();

        assertFalse(AiSubsystemNodes.sync(data, true));
        assertFalse(data.isAllocated(integrationNode.getId()));
        assertFalse(AiSubsystemNodes.isActive(data, true));
    }

    @Test
    void anAutomatedShipCanStillUnchooseItsRootAndLosesTheFreeIntegrationNode() {
        ShipSkillData data = rooted();
        AiSubsystemNodes.sync(data, true);
        AiSubsystemNodes.select(data, top);

        assertTrue(StartingRoots.canUnchoose(data));
        assertTrue(StartingRoots.unchoose(data));

        assertFalse(data.isAllocated(integrationNode.getId()));
        assertFalse(data.isAllocated(top.getId()));
        assertFalse(AiSubsystemNodes.sync(data, true));
    }

    @Test
    void aWholeTreeRespecLeavesTheFreeAiSubsystemsForTheRootToRelease() {
        ShipSkillData data = rooted();
        SkillNode hull = small("hull_1", root.getId());
        ShipTrees.allocate(data, hull, 1);
        AiSubsystemNodes.sync(data, true);
        AiSubsystemNodes.select(data, top);

        List<SkillNode> plan = RespecPlan.of(data, SkillTree.topology(), root.getId(), root);

        assertEquals(List.of(hull, root), plan);
        ShipTrees.deallocate(data, hull);
        assertTrue(StartingRoots.unchoose(data));
        assertTrue(data.getAllocatedNodeIds().isEmpty());
    }

    @Test
    void anIntegratedAiSubsystemIntegrationKeepsTheRootChosen() {
        ShipSkillData data = rooted();
        data.integrate(integrationNode.getId());
        AiSubsystemNodes.sync(data, false);

        assertFalse(StartingRoots.canUnchoose(data));
    }

    @Test
    void npcTreesCarryTheirAiSubsystemPickInTheirTag() {
        ShipSkillData data = new ShipSkillData();

        NpcAiSubsystem.restore(data, top.getId());
        String tag = NpcTreeTag.encode(data, null);

        assertTrue(data.isAllocated(integrationNode.getId()));
        assertTrue(data.isIntegrated(integrationNode.getId()));
        assertSame(top, AiSubsystemNodes.selectedSubsystem(data));
        assertTrue(tag.contains("subsystem:" + top.getId()), tag);
        assertFalse(tag.contains("integrated:"), tag);
        assertFalse(tag.contains(integrationNode.getId()), tag);
    }

    @Test
    void anNpcTagRestoresItsAiSubsystemPick() {
        ShipSkillData data = rooted();
        NpcAiSubsystem.restore(data, top.getId());

        ShipSkillData decoded = NpcTreeTag.decode(NpcTreeTag.encode(data, null));

        assertSame(top, AiSubsystemNodes.selectedSubsystem(decoded));
        assertTrue(decoded.isIntegrated(integrationNode.getId()));
    }

    @Test
    void anNpcTagFromAnOlderSaveStillRestoresItsAiSubsystemPick() {
        ShipSkillData decoded = NpcTreeTag.decode(NpcTreeTag.PREFIX + "generated|0|" + root.getId() + "|station:" + right.getId());

        assertSame(right, AiSubsystemNodes.selectedSubsystem(decoded));
        assertTrue(decoded.isIntegrated(integrationNode.getId()));
    }
}
