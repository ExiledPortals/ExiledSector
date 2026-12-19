package exiledsector.skills.npc.record;

import exiledsector.skills.NodeReplacements;
import exiledsector.skills.IntegratedEffects;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTreeLinks;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.items.hull.HullUpgradePoints;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.items.anchor.WormholeAnchorLinks;
import exiledsector.items.TestItemRows;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcTreeTagTest {

    private static final String HEGEMONY_ANCHOR = "npc:wormhole_anchor_hegemony/0";

    @BeforeEach
    void setUp() throws Exception {
        register("root", type("root_type", SkillTier.ROOT));
        register("a", type("a_type", SkillTier.SMALL), "root");
        registered(type("hull_option", SkillTier.SMALL));
        registered(type("flux_option", SkillTier.SMALL));
        register("optional_1", new SkillType.Builder("optional", "optional", "a.png", SkillTier.SMALL)
                .choiceOptionIds(List.of("flux_option", "hull_option")).build(), "a");
        register("b", type("b_type", SkillTier.NOTABLE), "optional_1");
        registerVolumeSubroutine();
        registerHegemonyAnchor();
    }

    private static SkillType type(String id, SkillTier tier) {
        return new SkillType.Builder(id, id, "a.png", tier).build();
    }

    private static void registerVolumeSubroutine() throws Exception {
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "volume_subroutine").put("kind", "MODSPEC_CACHE")));
    }

    private static void registerHegemonyAnchor() throws Exception {
        SkillTree.register(new SkillNode("hegemony_2", registered(type("wormhole_exit", SkillTier.WORMHOLE_EXIT)), List.of(), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("hegemony")));
        SkillTree.register(new SkillNode("pride", registered(type("pride_type", SkillTier.NOTABLE)), List.of("hegemony_2"), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("hegemony")));
        WormholeAnchorDefinitions.register(new JSONArray().put(new JSONObject().put("id", "wormhole_anchor_hegemony").put("volume", "hegemony")
                .put("exit_node", "hegemony_2").put("name", "Hegemony Anchor").put("icon", "graphics/exiledSector/tree/base/nav_relay.png").put("rarity", "10")
                .put("description", "Opens a wormhole.")));
        WormholeAnchorLinks.install();
    }

    private static void register(String id, SkillType type, String... connectedTo) {
        registered(type);
        SkillTree.register(new SkillNode(id, type, List.of(connectedTo), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
    }

    private static ShipSkillData build(int nodeCount) {
        ShipSkillData data = NpcTreeRoots.rootedTree(SkillTree.get("root"), nodeCount);
        List<String> order = List.of("a", "optional_1", "b");
        for (int i = 0; i < Math.min(nodeCount, order.size()); i++) {
            SkillNode node = SkillTree.get(order.get(i));
            if (node.getType().isChoice()) {
                ShipTrees.selectOption(data, node, SkillTree.getType("hull_option"), 1);
            } else {
                ShipTrees.allocate(data, node, 1);
            }
        }
        return data;
    }

    private static ShipSkillData withSocket() {
        register("socket_1", type("socket", SkillTier.SOCKET), "a");
        ShipSkillData data = NpcTreeRoots.rootedTree(SkillTree.get("root"), 2);
        ShipTrees.allocate(data, SkillTree.get("a"), 1);
        ShipTrees.allocate(data, SkillTree.get("socket_1"), 1);
        return data;
    }

    private static void registerStableLocation(String id, float x, float y) {
        SkillType stableLocation = SkillTree.getType("stable_location") != null ? SkillTree.getType("stable_location")
                : registered(type("stable_location", SkillTier.STABLE_LOCATION));
        SkillTree.register(new SkillNode(id, stableLocation, List.of("a"), x, y, SkillNodeDecoration.NONE, List.of()));
    }

    private static ShipSkillData withOpenHegemonyVolume() {
        registerStableLocation("stable_1", 0f, 0f);
        ShipSkillData data = NpcTreeRoots.rootedTree(SkillTree.get("root"), 2);
        ShipTrees.allocate(data, SkillTree.get("a"), 1);
        ShipTrees.allocate(data, SkillTree.get("stable_1"), 1);
        data.socketItem("stable_1", HEGEMONY_ANCHOR);
        ShipTrees.openAnchorWormholes(data, 100);
        ShipTrees.allocate(data, SkillTree.get("pride"), 1);
        return data;
    }

    @Test
    void anNpcAnchorSurvivesEncodingAndDecodingAndReopensItsExit() {
        ShipSkillData data = withOpenHegemonyVolume();

        String tag = NpcTreeTag.encode(data, null);
        ShipSkillData restored = NpcTreeTag.decode(tag);

        assertEquals("exiledSector_npcTree|generated|2|root,a,stable_1,hegemony_2,pride|sockets:stable_1=" + HEGEMONY_ANCHOR, tag);
        assertEquals(Map.of("stable_1", HEGEMONY_ANCHOR), restored.getSocketedItems());
        assertEquals(List.copyOf(data.getAllocatedNodeIds()), List.copyOf(restored.getAllocatedNodeIds()));
        assertTrue(restored.isFreeNode("hegemony_2"));
        assertEquals("stable_1", ShipTreeLinks.wormholePartner(restored, SkillTree.get("hegemony_2")));
    }

    @Test
    void anAnchorSavedInASubroutineSocketMovesToTheNearestEmptyStableLocationTheTreeAllocates() {
        register("socket_1", type("socket", SkillTier.SOCKET), "a");
        registerStableLocation("stable_far", 900f, 0f);
        registerStableLocation("stable_near", 100f, 0f);
        registerStableLocation("stable_unallocated", 10f, 0f);

        ShipSkillData restored = NpcTreeTag.decode("exiledSector_npcTree|generated|5|root,a,socket_1,stable_far,stable_near,hegemony_2,pride"
                + "|sockets:socket_1=" + HEGEMONY_ANCHOR);

        assertEquals(Map.of("stable_near", HEGEMONY_ANCHOR), restored.getSocketedItems());
        assertTrue(restored.isAllocated("hegemony_2") && restored.isAllocated("pride"));
    }

    @Test
    void anAnchorSavedInASubroutineSocketOfATreeWithoutAStableLocationIsDroppedWithItsVolume() {
        register("socket_1", type("socket", SkillTier.SOCKET), "a");
        SkillTree.register(new SkillNode("hegemony_2", SkillTree.getType("wormhole_exit"), List.of("pride"), 0f, 0f, SkillNodeDecoration.NONE,
                List.of("hegemony")));

        ShipSkillData restored = NpcTreeTag.decode("exiledSector_npcTree|generated|5|root,a,socket_1,hegemony_2,pride|sockets:socket_1=" + HEGEMONY_ANCHOR);

        assertTrue(restored.getSocketedItems().isEmpty());
        assertEquals(List.of("root", "a", "socket_1"), List.copyOf(restored.getAllocatedNodeIds()));
    }

    @Test
    void everySavedNpcItemThatIsNotAnAnchorIsDropped() {
        withSocket();

        for (String itemId : List.of("npc:volume_subroutine/-42", "npc:volume_subroutine/-42/HULL_MULT:5;ARMOR_PERCENT:-0.25",
                "npc:domain_subroutine_military/5", "npc:not_loaded_subroutine/5")) {
            ShipSkillData decoded = NpcTreeTag.decode("exiledSector_npcTree|generated|2|root,a,socket_1|sockets:socket_1=" + itemId);

            assertNull(decoded.getSocketedItem("socket_1"), itemId);
            assertTrue(decoded.isAllocated("socket_1"));
        }
    }

    @Test
    void sectionsAndTheirItemsFromSavedTagsAreDropped() {
        withSocket();

        ShipSkillData sections = NpcTreeTag.decode("exiledSector_npcTree|generated|2|root,a,socket_1|frameworkTypes:bridge+reactor+flight_deck"
                + "|frameworkSockets:flight_deck=npc:deck_basic/3");
        ShipSkillData legacy = NpcTreeTag.decode("exiledSector_npcTree|generated|2|root,a|framework:npcfw:CRUISER/RARE/bridge/1"
                + "|frameworkSockets:0=npc:x/1");

        for (ShipSkillData decoded : List.of(sections, legacy)) {
            assertEquals(List.of(), decoded.getUnlockedSectionIds());
            assertEquals(Map.of(), decoded.getSectionItems());
        }
        assertEquals("exiledSector_npcTree|generated|2|root,a,socket_1", NpcTreeTag.encode(sections, null));
    }

    @Test
    void aSavedTreeSocketHoldingASectionItemIsDroppedOnRestore() throws Exception {
        withSocket();
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "gunners").put("section", "weapon_mount")
                .put("name", "Gunners").put("prefixes", "HULL_MULT:4:6")));
        ShipSkillData decoded = NpcTreeTag.decode("exiledSector_npcTree|generated|2|root,a,socket_1|sockets:socket_1=npc:gunners/5");

        assertNull(decoded.getSocketedItem("socket_1"));
    }

    @Test
    void socketEntriesThatAreNotNpcItemsOrNotSocketsAreIgnored() {
        withSocket();

        ShipSkillData decoded = NpcTreeTag.decode(
                "exiledSector_npcTree|generated|2|root,a,socket_1|sockets:socket_1=socketable_7,a=npc:x/1,missing=npc:x/1,socket_1");

        assertTrue(decoded.getSocketedItems().isEmpty());
        assertTrue(decoded.isAllocated("socket_1"));
    }

    @Test
    void encodesTheLevelAndEveryAllocatedNodeWithItsOptionInOrder() {
        String tag = NpcTreeTag.encode(build(3), null);

        assertEquals("exiledSector_npcTree|generated|3|root,a,optional_1=hull_option,b", tag);
    }

    @Test
    void theBuildRoleRidesAlongWithoutChangingTheDecodedTree() {
        ShipSkillData built = build(3);
        String plainTag = NpcTreeTag.encode(built, null);

        String tag = NpcTreeTag.encode(built, "brawler");

        assertEquals(plainTag + "|role:brawler", tag);
        assertEquals("brawler", NpcTreeTag.roleId(tag));
        assertNull(NpcTreeTag.roleId(plainTag));
        assertEquals(List.copyOf(built.getAllocatedNodeIds()), List.copyOf(NpcTreeTag.decode(tag).getAllocatedNodeIds()));
        assertEquals(plainTag, NpcTreeTag.encode(built, "bad|role"));
    }

    @Test
    void decodingRestoresTheExactTreeTheBuilderMade() {
        ShipSkillData built = build(5);

        ShipSkillData restored = NpcTreeTag.decode(NpcTreeTag.encode(built, null));

        assertEquals(List.copyOf(built.getAllocatedNodeIds()), List.copyOf(restored.getAllocatedNodeIds()));
        assertEquals("hull_option", restored.getChoiceSelection("optional_1"));
        assertEquals(built.getLevel(), restored.getLevel());
        assertEquals(built.getBankedFreeAllocations(), restored.getBankedFreeAllocations());
        assertEquals(2, restored.getBankedFreeAllocations());
        assertTrue(restored.isFreeNode("a"));
        assertTrue(restored.isFreeNode("b"));
        assertFalse(restored.isFreeNode("root"));
        assertEquals(0, ShipTrees.getSpentOp(restored, 1));
        assertTrue(restored.isNpcBuild());
    }

    @Test
    void anNpcBuildHasNoHullUpgradesBeforeAndAfterTheTagAndACapturedShipStartsAtThePlayersPoints() {
        ShipSkillData built = build(5);
        ShipSkillData restored = NpcTreeTag.decode(NpcTreeTag.encode(built, null));

        for (ShipSkillData npcShip : List.of(built, restored)) {
            assertEquals(0, npcShip.getStoredHullUpgradePoints());
            assertEquals(List.of(), npcShip.getUnlockedSectionIds());
            assertEquals(Map.of(), npcShip.getSectionItems());
            assertEquals(0, HullUpgradePoints.of(npcShip));
        }
        restored.clearNpcBuild();
        assertEquals(HullUpgradePoints.STARTING_POINTS, HullUpgradePoints.of(restored));
        assertEquals(HullUpgradePoints.STARTING_POINTS, HullUpgradePoints.unspent(restored));
    }

    @Test
    void nodesChargedWithFreedOpStayChargedThroughTheTag() {
        ShipSkillData built = NpcTreeRoots.rootedTree(SkillTree.get("root"), 1);
        ShipTrees.allocate(built, SkillTree.get("a"), 3);
        ShipTrees.selectOption(built, SkillTree.get("optional_1"), SkillTree.getType("hull_option"), 3);
        ShipTrees.allocate(built, SkillTree.get("b"), 3);

        String tag = NpcTreeTag.encode(built, null);
        ShipSkillData restored = NpcTreeTag.decode(tag);

        assertEquals("exiledSector_npcTree|generated|1|root,a,optional_1=hull_option,b", tag);
        assertEquals(6, ShipTrees.getSpentOp(restored, 3));
        assertEquals(0, restored.getBankedFreeAllocations());
        assertTrue(restored.isFreeNode("a"));
        assertFalse(restored.isFreeNode("b"));
        assertEquals(List.copyOf(built.getAllocatedNodeIds()), List.copyOf(restored.getAllocatedNodeIds()));
        assertEquals("hull_option", restored.getChoiceSelection("optional_1"));
    }

    @Test
    void tagsSavedWithAPerNodeCostStillDecodeToTheSameTree() {
        ShipSkillData built = NpcTreeRoots.rootedTree(SkillTree.get("root"), 1);
        ShipTrees.allocate(built, SkillTree.get("a"), 3);
        ShipTrees.selectOption(built, SkillTree.get("optional_1"), SkillTree.getType("hull_option"), 3);
        ShipTrees.allocate(built, SkillTree.get("b"), 3);

        ShipSkillData restored = NpcTreeTag.decode("exiledSector_npcTree|bulwark|1|root,a,optional_1=hull_option,b|3");

        assertEquals(List.copyOf(built.getAllocatedNodeIds()), List.copyOf(restored.getAllocatedNodeIds()));
        assertEquals(ShipTrees.getSpentOp(built, 3), ShipTrees.getSpentOp(restored, 3));
        assertTrue(restored.isFreeNode("a"));
        assertFalse(restored.isFreeNode("b"));
    }

    @Test
    void findsTheNpcTreeTagAmongAVariantsTags() {
        String tag = NpcTreeTag.encode(build(1), null);

        assertEquals(tag, NpcTreeTag.find(TestVariant.variant().tags("exiledSector_installed_x", tag).build()));
        assertNull(NpcTreeTag.find(TestVariant.variant().tags("exiledSector_installed_x").build()));
        assertNull(NpcTreeTag.find(null));
    }

    @Test
    void treesSavedUnderAHandMadeBuildNameStillDecode() {
        ShipSkillData restored = NpcTreeTag.decode("exiledSector_npcTree|lowtech_bulwark|3|root,a,optional_1=hull_option,b");

        assertEquals(List.of("root", "a", "optional_1", "b"), List.copyOf(restored.getAllocatedNodeIds()));
    }

    @Test
    void malformedTagsDecodeToNull() {
        assertNull(NpcTreeTag.decode(null));
        assertNull(NpcTreeTag.decode("exiledSector_installed_heavyarmor"));
        assertNull(NpcTreeTag.decode("exiledSector_npcTree|bulwark|3"));
        assertNull(NpcTreeTag.decode("exiledSector_npcTree|bulwark|three|root,a"));
        assertNull(NpcTreeTag.decode("exiledSector_npcTree||3|root,a"));
    }

    @Test
    void anUnknownRootRestoresAnEmptyNpcTree() {
        ShipSkillData restored = NpcTreeTag.decode("exiledSector_npcTree|bulwark|3|missing_root,a");

        assertTrue(restored.getAllocatedNodeIds().isEmpty());
        assertTrue(restored.isNpcBuild());
    }

    @Test
    void unknownNodesAndInvalidOptionsAreSkippedAndTheNodesBehindThemReleased() {
        ShipSkillData restored = NpcTreeTag.decode("exiledSector_npcTree|bulwark|3|root,a,gone_node,optional_1=bogus,b");

        assertEquals(List.of("root", "a"), List.copyOf(restored.getAllocatedNodeIds()));
    }

    @Test
    void aRenamedRootStillDecodesItsTree() throws Exception {
        NodeReplacements.register(new JSONArray().put(new JSONObject().put("old", "old_root").put("new", "root")));
        ShipSkillData restored = NpcTreeTag.decode("exiledSector_npcTree|bulwark|3|old_root,a");

        assertEquals(List.of("root", "a"), List.copyOf(restored.getAllocatedNodeIds()));
    }

    private static SkillType integrableType(String id) {
        return new SkillType.Builder(id, id, "a.png", SkillTier.NOTABLE)
                .effects(List.of(new SkillTypeEffect(ShieldSkillEffect.SHIELD_UPKEEP_MULT, -10f)))
                .integratedEffects(new IntegratedEffects(List.of(new SkillTypeEffect(ShieldSkillEffect.SHIELD_UPKEEP_MULT, -20f)), List.of(), List.of()))
                .build();
    }

    private static ShipSkillData withIntegrableNodes() {
        register("shields_1", integrableType("shields"), "a");
        register("armor_1", integrableType("armor"), "a");
        ShipSkillData data = NpcTreeRoots.rootedTree(SkillTree.get("root"), 2);
        ShipTrees.allocate(data, SkillTree.get("a"), 1);
        ShipTrees.allocate(data, SkillTree.get("shields_1"), 1);
        return data;
    }

    @Test
    void integratedNodesSurviveEncodingAndDecodingAfterTheGrants() {
        ShipSkillData data = withIntegrableNodes();
        ShipTrees.allocateFleetGrant(data, SkillTree.get("armor_1"));
        data.integrate("shields_1");

        String tag = NpcTreeTag.encode(data, null);
        ShipSkillData decoded = NpcTreeTag.decode(tag);

        assertEquals("exiledSector_npcTree|generated|2|root,a,shields_1|granted:armor_1|integrated:shields_1", tag);
        assertEquals(Set.of("shields_1"), decoded.getIntegratedNodeIds());
        assertEquals(tag, NpcTreeTag.encode(decoded, null));
    }

    @Test
    void decodingDropsIntegrationsOfNodesTheTreeNoLongerHolds() {
        withIntegrableNodes();

        ShipSkillData decoded = NpcTreeTag.decode("exiledSector_npcTree|generated|2|root,a|integrated:shields_1,armor_1");

        assertEquals(Set.of(), decoded.getIntegratedNodeIds());
    }

    @Test
    void marksAsManyAllocatedIntegrableNodesAsTheCountAllows() {
        ShipSkillData data = withIntegrableNodes();
        ShipTrees.allocateFleetGrant(data, SkillTree.get("armor_1"));

        NpcIntegratedNodes.mark(data, 3, List.of(), new Random(1));

        assertEquals(Set.of("shields_1"), data.getIntegratedNodeIds());
    }
}
