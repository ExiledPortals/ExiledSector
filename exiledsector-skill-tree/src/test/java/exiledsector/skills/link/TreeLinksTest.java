package exiledsector.skills.link;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.TestCraftingMaterials;
import exiledsector.items.custody.ShipPlace;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.TestTrees;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class TreeLinksTest {

    private static final String HULL = "hammerhead";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final List<FleetMemberAPI> fleetMembers = new ArrayList<>();
    private final Map<String, Integer> feedstock = new HashMap<>();
    private CraftingMaterials wallet;
    private FleetMemberAPI parent;
    private FleetMemberAPI child;
    private ShipSkillData parentTree;
    private ShipSkillData childTree;

    @BeforeEach
    void setUp() {
        when(game.playerFleetData().getMembersListCopy()).thenAnswer(invocation -> new ArrayList<>(fleetMembers));
        parent = ship("parent", HULL, HullSize.DESTROYER);
        child = ship("child", HULL, HullSize.DESTROYER);
        parentTree = ShipSkillDataManager.get("parent");
        childTree = ShipSkillDataManager.get("child");
        parentTree.incrementLevel();
        parentTree.incrementLevel();
        feedstock.put(TreeLinkRules.FEEDSTOCK_ID, 10_000);
        wallet = TestCraftingMaterials.stored(feedstock);
    }

    private FleetMemberAPI ship(String id, String hullId, HullSize hullSize) {
        FleetMemberAPI member = TestMember.member(id).shipName("ISS " + id).hullId(hullId).hullSize(hullSize).build();
        fleetMembers.add(member);
        return member;
    }

    private void assertRunsTheParentsTree(ShipSkillData resolved) {
        assertNotSame(parentTree, resolved);
        assertNotSame(childTree, resolved);
        assertEquals(parentTree.getLevel(), resolved.getLevel());
    }

    private static ShipPlace inFleet(FleetMemberAPI member) {
        return ShipPlace.of(member, ShipPlace.Kind.PLAYER_FLEET);
    }

    private int feedstockLeft() {
        return wallet.count(TreeLinkRules.FEEDSTOCK_ID);
    }

    @Test
    void linkingChargesAFlatCostByHullSize() {
        assertTrue(TreeLinkRules.link(parent, child, wallet));

        assertEquals(10_000 - TreeLinkRules.linkCost(HullSize.DESTROYER), feedstockLeft());
        assertEquals("parent", TreeLinks.parentOf("child"));
        assertTrue(TreeLinks.isParent("parent"));
        assertTrue(TreeLinks.isParent("parent"));
    }

    @Test
    void costsGrowWithHullSize() {
        assertTrue(TreeLinkRules.linkCost(HullSize.FRIGATE) < TreeLinkRules.linkCost(HullSize.DESTROYER));
        assertTrue(TreeLinkRules.linkCost(HullSize.DESTROYER) < TreeLinkRules.linkCost(HullSize.CRUISER));
        assertTrue(TreeLinkRules.linkCost(HullSize.CRUISER) < TreeLinkRules.linkCost(HullSize.CAPITAL_SHIP));
    }

    @Test
    void aLinkedShipRunsItsParentsTreeAndGetsItsOwnBackWhenUnlinked() {
        TreeLinkRules.link(parent, child, wallet);

        assertRunsTheParentsTree(ShipRecords.resolve(child, child.getVariant()));
        assertSame(ShipRecords.resolve(child, child.getVariant()), TreeLinks.runningTree("child"));
        assertSame(parentTree, ShipRecords.resolve(parent, parent.getVariant()));

        assertTrue(TreeLinkRules.unlink("child"));

        assertSame(childTree, ShipRecords.resolve(child, child.getVariant()));
        assertEquals(10_000 - TreeLinkRules.linkCost(HullSize.DESTROYER), feedstockLeft());
    }

    @Test
    void aLinkIsDormantWhileTheParentIsOutOfTheFleet() {
        TreeLinkRules.link(parent, child, wallet);
        fleetMembers.remove(parent);
        TreeLinks.playerFleetSynced();

        assertSame(childTree, ShipRecords.resolve(child, child.getVariant()));
        assertEquals("parent", TreeLinks.parentOf("child"));

        fleetMembers.add(parent);
        TreeLinks.playerFleetSynced();

        assertRunsTheParentsTree(ShipRecords.resolve(child, child.getVariant()));
    }

    @Test
    void moduleRecordsOfALinkedShipResolveToTheParentsModuleRecords() {
        ShipSkillData parentModuleTree = ShipSkillDataManager.get(ShipRecords.moduleRecordId("parent", "WS0001"));
        parentModuleTree.incrementLevel();
        FleetMemberAPI childModule = TestMember.member(ShipRecords.moduleRecordId("child", "WS0001")).build();
        TreeLinkRules.link(parent, child, wallet);

        assertEquals(1, ShipRecords.resolve(childModule, childModule.getVariant()).getLevel());
        assertEquals(1, TreeLinks.runningTree(childModule.getId()).getLevel());
        assertTrue(TreeLinks.runsLinkedTree(childModule.getId()));
    }

    @Test
    void onlyShipsOfTheSameBaseHullCanLink() {
        FleetMemberAPI other = ship("other", "enforcer", HullSize.DESTROYER);

        assertEquals(TreeLinkRules.LinkBlock.OTHER_HULL_TYPE, TreeLinkRules.linkBlock(parent, other, 10_000));
        assertFalse(TreeLinkRules.link(parent, other, wallet));
        assertEquals(10_000, feedstockLeft());
    }

    @Test
    void stationsCannotLink() {
        FleetMemberAPI station = TestMember.member("station").hullId(HULL).station().build();
        fleetMembers.add(station);

        assertEquals(TreeLinkRules.LinkBlock.NOT_LINKABLE, TreeLinkRules.linkBlock(parent, station, 10_000));
    }

    @Test
    void aShipLinksToOneParentAndAParentIsNeverLinked() {
        FleetMemberAPI secondParent = ship("second", HULL, HullSize.DESTROYER);
        TreeLinkRules.link(parent, child, wallet);

        assertEquals(TreeLinkRules.LinkBlock.LINKED_ELSEWHERE, TreeLinkRules.linkBlock(secondParent, child, 10_000));
        assertEquals(TreeLinkRules.LinkBlock.LEADS_LINKS, TreeLinkRules.linkBlock(secondParent, parent, 10_000));
        assertEquals(TreeLinkRules.LinkBlock.NOT_LINKABLE, TreeLinkRules.linkBlock(child, secondParent, 10_000));
    }

    @Test
    void anUnaffordableLinkChargesNothing() {
        feedstock.put(TreeLinkRules.FEEDSTOCK_ID, TreeLinkRules.linkCost(HullSize.DESTROYER) - 1);

        assertEquals(TreeLinkRules.LinkBlock.CANNOT_AFFORD, TreeLinkRules.linkBlock(parent, child, feedstockLeft()));
        assertFalse(TreeLinkRules.link(parent, child, wallet));
        assertNull(TreeLinks.parentOf("child"));
        assertEquals(TreeLinkRules.linkCost(HullSize.DESTROYER) - 1, feedstockLeft());
    }

    @Test
    void aLockedTreeCannotBeLinkedWhileMasterSchematicsAreRequired() {
        MasterSchematic.requiredWhen(() -> true);
        parentTree.unlockSkillTree();

        assertEquals(TreeLinkRules.LinkBlock.TREE_LOCKED, TreeLinkRules.linkBlock(parent, child, 10_000));

        childTree.unlockSkillTree();

        assertNull(TreeLinkRules.linkBlock(parent, child, 10_000));
    }

    @Test
    void forgettingTheParentDropsItsLinksAndForgettingAChildDropsOnlyThatLink() {
        FleetMemberAPI secondChild = ship("second", HULL, HullSize.DESTROYER);
        TreeLinkRules.link(parent, child, wallet);
        TreeLinkRules.link(parent, secondChild, wallet);

        TreeLinkCustody.INSTANCE.forgetShip("child");

        assertNull(TreeLinks.parentOf("child"));
        assertEquals("parent", TreeLinks.parentOf("second"));

        TreeLinkCustody.INSTANCE.forgetShip("parent");

        assertNull(TreeLinks.parentOf("second"));
        assertFalse(TreeLinks.isParent("parent"));
    }

    @Test
    void aRecoveredWreckKeepsItsLinkUnderItsNewId() {
        TreeLinkRules.link(parent, child, wallet);

        TreeLinkCustody.INSTANCE.moveShip("child", "child_recovered");
        TreeLinkCustody.INSTANCE.moveShip("parent", "parent_recovered");

        assertEquals("parent_recovered", TreeLinks.parentOf("child_recovered"));
        assertNull(TreeLinks.parentOf("child"));
    }

    @Test
    void shipsNoLongerOwnedLoseTheirLinksUnlessLostInCombat() {
        FleetMemberAPI secondChild = ship("second", HULL, HullSize.DESTROYER);
        TreeLinkRules.link(parent, child, wallet);
        TreeLinkRules.link(parent, secondChild, wallet);

        TreeLinkCustody.INSTANCE.reconcileFittings(Map.of("parent", inFleet(parent), "child", inFleet(child)), Set.of("second"), null);

        assertEquals("parent", TreeLinks.parentOf("child"));
        assertEquals("parent", TreeLinks.parentOf("second"));

        TreeLinkCustody.INSTANCE.reconcileFittings(Map.of("parent", inFleet(parent)), Set.of(), null);

        assertFalse(TreeLinks.isParent("parent"));
    }

    @Test
    void relinkedShipsAreReportedOnceForTheirNextSync() {
        TreeLinks.takeChildrenChangedSinceLastSync();
        TreeLinkRules.link(parent, child, wallet);

        assertEquals(Set.of("child"), TreeLinks.takeChildrenChangedSinceLastSync());
        assertEquals(Set.of(), TreeLinks.takeChildrenChangedSinceLastSync());

        fleetMembers.remove(parent);
        TreeLinks.playerFleetSynced();

        assertEquals(Set.of("child"), TreeLinks.takeChildrenChangedSinceLastSync());
    }

    @Test
    void activeChildrenListOnlyLinkedShipsInTheFleet() {
        FleetMemberAPI secondChild = ship("second", HULL, HullSize.DESTROYER);
        TreeLinkRules.link(parent, child, wallet);
        TreeLinkRules.link(parent, secondChild, wallet);
        fleetMembers.remove(secondChild);
        TreeLinks.playerFleetSynced();

        assertEquals(List.of(child), TreeLinks.activeChildren(parent));
        assertEquals("parent", TreeLinks.activeParentId("child"));
        assertNull(TreeLinks.activeParentId("second"));
        assertEquals(0, ShipRecords.resolve(secondChild, secondChild.getVariant()).getLevel());
    }
    @Test
    void aShipShortOfOpStillLinksAndSkipsTheNewestNodes() {
        SkillNode root = TestTrees.node("root", SkillTier.ROOT);
        TestTrees.small("first", "root");
        TestTrees.small("second", "first");
        StartingRoots.choose(parentTree, root);
        int opCostPerNode = SkillNodeOpCost.perNode(HullSize.DESTROYER);
        ShipTrees.allocate(parentTree, SkillTree.get("first"), opCostPerNode);
        ShipTrees.allocate(parentTree, SkillTree.get("second"), opCostPerNode);
        FleetMemberAPI roomy = TestMember.member("roomy").shipName("ISS roomy")
                .hullSpec(TestHullSpec.hullSpec(HULL).hullSize(HullSize.DESTROYER).ordnancePoints(2 * opCostPerNode).build()).build();
        fleetMembers.add(roomy);

        assertNull(TreeLinkRules.linkBlock(parent, child, 10_000));
        assertTrue(TreeLinkRules.link(parent, child, wallet));
        assertTrue(TreeLinkRules.link(parent, roomy, wallet));
        TreeLinks.measureOpRoom(child, child.getVariant());
        TreeLinks.measureOpRoom(roomy, roomy.getVariant());

        assertEquals(List.of("second", "first"), TreeLinks.heldBackNodeIds("child"));
        assertEquals(List.of(), TreeLinks.heldBackNodeIds("roomy"));
    }
    @Test
    void aLinkedShipWithoutOpForTheParentsNewestNodesRunsTheTreeWithoutThem() {
        SkillNode root = TestTrees.node("root", SkillTier.ROOT);
        TestTrees.small("first", "root");
        TestTrees.small("second", "first");
        TestTrees.small("third", "second");
        StartingRoots.choose(parentTree, root);
        int opCostPerNode = SkillNodeOpCost.perNode(HullSize.DESTROYER);
        FleetMemberAPI tight = TestMember.member("tight").shipName("ISS tight")
                .hullSpec(TestHullSpec.hullSpec(HULL).hullSize(HullSize.DESTROYER).ordnancePoints(opCostPerNode).build()).build();
        fleetMembers.add(tight);
        TreeLinkRules.link(parent, tight, wallet);
        TreeLinks.measureOpRoom(tight, tight.getVariant());

        ShipTrees.allocate(parentTree, SkillTree.get("first"), opCostPerNode);
        ShipTrees.allocate(parentTree, SkillTree.get("second"), opCostPerNode);
        ShipTrees.allocate(parentTree, SkillTree.get("third"), opCostPerNode);

        assertEquals(List.of("third", "second"), TreeLinks.heldBackNodeIds("tight"));
        ShipSkillData runningTree = TreeLinks.runningTree("tight");
        assertEquals(Set.of("root", "first"), runningTree.getAllocatedNodeIds());
        assertSame(runningTree, ShipRecords.resolve(tight, tight.getVariant()));
        assertEquals(Set.of("root", "first", "second", "third"), parentTree.getAllocatedNodeIds());

        ShipTrees.deallocate(parentTree, SkillTree.get("third"));

        assertEquals(List.of("second"), TreeLinks.heldBackNodeIds("tight"));
    }
    @Test
    void freeNodesStayUnlessTheyHangOffAHeldBackNode() {
        SkillNode root = TestTrees.node("root", SkillTier.ROOT);
        TestTrees.small("first", "root");
        TestTrees.small("second", "first");
        TestTrees.small("side", "first");
        TestTrees.small("tail", "second");
        StartingRoots.choose(parentTree, root);
        int opCostPerNode = SkillNodeOpCost.perNode(HullSize.DESTROYER);
        FleetMemberAPI tight = TestMember.member("tight").shipName("ISS tight")
                .hullSpec(TestHullSpec.hullSpec(HULL).hullSize(HullSize.DESTROYER).ordnancePoints(opCostPerNode).build()).build();
        fleetMembers.add(tight);
        TreeLinkRules.link(parent, tight, wallet);
        TreeLinks.measureOpRoom(tight, tight.getVariant());

        ShipTrees.allocate(parentTree, SkillTree.get("first"), opCostPerNode);
        ShipTrees.allocate(parentTree, SkillTree.get("second"), opCostPerNode);
        parentTree.addFreeAllocation();
        ShipTrees.allocate(parentTree, SkillTree.get("side"), opCostPerNode);
        parentTree.addFreeAllocation();
        ShipTrees.allocate(parentTree, SkillTree.get("tail"), opCostPerNode);

        assertEquals(List.of("second", "tail"), TreeLinks.heldBackNodeIds("tight"));
        assertEquals(Set.of("root", "first", "side"), TreeLinks.runningTree("tight").getAllocatedNodeIds());
    }

    @Test
    void aVariantWithoutItsFleetMemberStillResolvesToTheLinkedTree() {
        FleetMemberAPI tagged = TestMember.member("tagged").shipName("ISS tagged").hullId(HULL).hullSize(HullSize.DESTROYER)
                .variantTags(ShipRecords.SHIP_TAG_PREFIX + "tagged").build();
        fleetMembers.add(tagged);
        ShipSkillDataManager.get("tagged");
        TreeLinkRules.link(parent, tagged, wallet);

        assertRunsTheParentsTree(ShipRecords.resolve(null, tagged.getVariant()));
    }
}
