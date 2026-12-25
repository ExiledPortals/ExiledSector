package exiledsector.items.subroutine;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.custody.SocketLimits;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.doctrine.DoctrineRewriter;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.allocation.AllocatedSkillEffects;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.TreeReach;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectNames;
import exiledsector.skills.skilleffect.shipsystem.SystemSwapBacking;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RadiusUniquesTest {

    private static final String MEEK = "meek";
    private static final String LEAP = "leap";
    private static final String CHAOTIC = "chaotic";
    private static final String DOCTRINE = "doctrine";
    private static final SkillEffect HULL = SkillEffect.byName("HULL_MULT");

    @RegisterExtension
    final SocketTreeFixture socketTree = new SocketTreeFixture();

    private SkillNode socket;
    private SkillNode secondSocket;
    private SkillNode nearNotable;
    private SkillNode nearSmall;
    private SkillNode farSmall;
    private SkillNode farNotable;
    private SkillNode island;
    private SkillNode beyondIsland;

    @BeforeEach
    void setUp() throws Exception {
        SkillTree.registerType(type("original", SkillTier.NOTABLE, "HULL_MULT", 7f));
        SkillTree.registerType(type("faraway", SkillTier.NOTABLE, "ARMOR_PERCENT", 10f));
        SkillTree.registerType(type("hull_small", SkillTier.SMALL, "HULL_MULT", 5f));
        SkillTree.registerType(new SkillType.Builder("socket_type", "Socket", "a.png", SkillTier.SOCKET).build());
        socket = node("socket", "socket_type", 0f, 0f, "bridge");
        secondSocket = node("second_socket", "socket_type", 9000f, 0f);
        nearNotable = node("near_notable", "original", 100f, 0f);
        nearSmall = node("near_small", "hull_small", -100f, 0f);
        farSmall = node("far_small", "hull_small", 5000f, 100f);
        farNotable = node("far_notable", "faraway", 5000f, 0f);
        node("bridge", "hull_small", 3000f, 0f, "socket", "island");
        island = node("island", "hull_small", 0f, 200f, "bridge", "beyond_island");
        beyondIsland = node("beyond_island", "hull_small", 0f, 800f, "island");
        TestItemRows.register(new JSONArray()
                .put(unique(MEEK, "RADIUS_SMALL_NODE_EFFECT_PERCENT:100:100"))
                .put(unique(LEAP, "RADIUS_NODES_ALLOCATE_UNCONNECTED:1:1"))
                .put(unique(CHAOTIC, "RADIUS_NOTABLES_COPY_OUTSIDE_NOTABLES:1:1"))
                .put(ItemFixtures.doctrineArchiveRow(DOCTRINE)));
        socketTree.loadUniqueRadii(new JSONArray().put(radius(MEEK, "extra_large")).put(radius(LEAP, "extra_large")).put(radius(CHAOTIC, "large")));
    }

    private static SkillType type(String id, SkillTier tier, String effectName, float magnitude) {
        return new SkillType.Builder(id, id, "a.png", tier).effects(List.of(new SkillTypeEffect(SkillEffect.byName(effectName), magnitude))).build();
    }

    private static SkillNode node(String id, String typeId, float x, float y, String... connectedTo) {
        SkillNode node = new SkillNode(id, SkillTree.getType(typeId), List.of(connectedTo), x, y, SkillNodeDecoration.NONE, List.of());
        SkillTree.register(node);
        return node;
    }

    private static JSONObject unique(String id, String lines) throws Exception {
        return ItemFixtures.subroutineRow(id, SubroutineKind.UNIQUE).put("unique", "true").put("lines", lines).put("socket_limit", "1");
    }

    private static JSONObject radius(String id, String size) throws Exception {
        return new JSONObject().put("id", id).put(UniqueSubroutineRadii.RADIUS_COLUMN, size);
    }

    private ShipSkillData shipWith(String definitionId, SkillNode... allocated) {
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, socket, 0);
        for (SkillNode node : allocated) {
            ShipTrees.allocate(data, node, 0);
        }
        Item item = ItemStore.get().add(ItemData.rolled(ItemDefinitions.get(definitionId), 7L));
        data.socketItem(socket.getId(), item.id());
        return data;
    }

    private AllocationCheck gate(ShipSkillData data) {
        ShipFacts frigate = ShipFactsFixture.of(HullSize.FRIGATE, ShieldType.FRONT).baseArmor(100f).build();
        DoctrineOverrides.bindShipFacts(data, () -> frigate);
        return new AllocationCheck(data, SkillTree.topology(), socket.getId(), new AllocationCheck.Budget(100, 1, 100),
                NodeEligibility.Context.of(data, frigate, null, null));
    }

    private static float hullFrom(List<SkillTypeEffect> effects) {
        return effects.stream().filter(effect -> effect.effect() == HULL).map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);
    }

    @Test
    void mightOfTheMeekSilencesNotablesAndDoublesSmallNodesInItsRadiusOnly() {
        ShipSkillData data = shipWith(MEEK, nearNotable, nearSmall, farSmall);

        RadiusUniques.Shaping shaping = RadiusUniques.of(data);
        assertTrue(shaping.silences(nearNotable.getId()));
        assertFalse(shaping.silences(nearSmall.getId()));
        assertEquals(2f, shaping.effectFactor(nearSmall.getId()), 1e-4f);
        assertEquals(1f, shaping.effectFactor(farSmall.getId()), 1e-4f);
        assertEquals(15f, hullFrom(AllocatedSkillEffects.treeEffects(data, AllocatedNode.of(data), HullSize.CRUISER)), 1e-4f);
        assertNotNull(RadiusUniques.nodeLine(data, nearNotable.getId()));
        assertNotNull(RadiusUniques.nodeLine(data, nearSmall.getId()));
        assertNull(RadiusUniques.nodeLine(data, farSmall.getId()));

        data.unsocketItem(socket.getId());
        assertEquals(17f, hullFrom(AllocatedSkillEffects.treeEffects(data, AllocatedNode.of(data), HullSize.CRUISER)), 1e-4f);
    }

    @Test
    void anUnallocatedSocketShapesNothing() {
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, nearNotable, 0);
        data.socketItem(socket.getId(), ItemStore.get().add(ItemData.rolled(ItemDefinitions.get(MEEK), 7L)).id());

        assertFalse(RadiusUniques.of(data).silences(nearNotable.getId()));
    }

    @Test
    void leapOfLogicAllocatesNodesInItsRadiusWithoutAConnectionAndTheyReachOnwards() {
        ShipSkillData plain = new ShipSkillData();
        ShipTrees.allocate(plain, socket, 0);
        assertEquals(AllocationCheck.Refusal.NOT_CONNECTED, gate(plain).allocation(island).refusal());

        ShipSkillData data = shipWith(LEAP);
        assertTrue(gate(data).allocation(island).allowed());
        assertEquals(AllocationCheck.Refusal.NOT_CONNECTED, gate(data).allocation(beyondIsland).refusal());

        ShipTrees.allocate(data, island, 0);
        assertTrue(gate(data).allocation(beyondIsland).allowed());
        ShipTrees.allocate(data, beyondIsland, 0);
        assertTrue(TreeReach.pathReachableAllocatedNodeIds(data, SkillTree.topology(), socket.getId())
                .containsAll(List.of(island.getId(), beyondIsland.getId())));

        data.unsocketItem(socket.getId());
        assertFalse(TreeReach.pathReachableAllocatedNodeIds(data, SkillTree.topology(), socket.getId()).contains(island.getId()));
        ShipTrees.releaseUnreachable(data, SkillTree.topology(), socket.getId());
        assertFalse(data.isAllocated(island.getId()));
        assertFalse(data.isAllocated(beyondIsland.getId()));
    }

    @Test
    void chaoticArchiveCopiesANotableFromOutsideItsRadiusAndBlocksTakingBoth() {
        ShipSkillData data = shipWith(CHAOTIC, farNotable);

        assertEquals("faraway", nearNotable.resolveEffectiveType(data).getId());
        assertEquals("faraway", farNotable.resolveEffectiveType(data).getId());
        assertEquals(farNotable.getId(), DoctrineOverrides.layer(data).copyPartner(nearNotable.getId()));
        assertEquals(NodeEligibility.Kind.TYPE_CONFLICT, gate(data).allocation(nearNotable).block().kind());
        assertNotNull(RadiusUniques.nodeLine(data, farNotable.getId()));

        data.unsocketItem(socket.getId());
        assertEquals("original", nearNotable.resolveEffectiveType(data).getId());
        assertTrue(gate(data).allocation(nearNotable).allowed());
    }

    @Test
    void chaoticArchiveKeepsItsSourceWhenANotableIsAddedOutsideItsRadius() {
        ShipSkillData data = shipWith(CHAOTIC);
        assertEquals(farNotable.getId(), DoctrineOverrides.layer(data).copyPartner(nearNotable.getId()));
        String newcomerId = "newcomer_0";
        for (int index = 0; !DoctrineRewriter.candidateOrder(7L, nearNotable.getId(), List.of(farNotable.getId(), newcomerId)).get(0).equals(newcomerId); index++) {
            newcomerId = "newcomer_" + (index + 1);
        }
        SkillTree.registerType(type("newcomer_type", SkillTier.NOTABLE, "ARMOR_PERCENT", 12f));
        node(newcomerId, "newcomer_type", 6000f, 0f);
        data.markChanged();

        assertEquals(farNotable.getId(), DoctrineOverrides.layer(data).copyPartner(nearNotable.getId()));
        assertEquals(newcomerId, DoctrineOverrides.layer(shipWith(CHAOTIC)).copyPartner(nearNotable.getId()),
                "a chaotic archive first used after the change copies the new notable");
    }

    @Test
    void chaoticArchiveLeavesANotableAloneWhenItAndItsOnlySourceAreBothAllocated() {
        ShipSkillData data = shipWith(CHAOTIC, nearNotable, farNotable);

        assertEquals("original", nearNotable.resolveEffectiveType(data).getId());
        assertNull(DoctrineOverrides.layer(data).copyPartner(nearNotable.getId()));
    }

    @Test
    void chaoticArchiveSharesTheDoctrineLimit() {
        ShipSkillData data = shipWith(CHAOTIC);
        ShipTrees.allocate(data, secondSocket, 0);

        assertTrue(SocketLimits.limitReached(ItemStore.get().add(ItemDefinitions.get(DOCTRINE), 9L), secondSocket.getId(), data.getSocketedItems()));
        assertFalse(SocketLimits.limitReached(ItemStore.get().add(ItemDefinitions.get(MEEK), 9L), secondSocket.getId(), data.getSocketedItems()));
    }

    @Test
    void aSystemSwapNotableSilencedByMightOfTheMeekLeavesRoomForAnotherSwap() {
        SkillEffect swap = SkillEffectNames.all().stream().sorted().map(SkillEffect::byName).filter(effect -> SystemSwapBacking.systemOf(effect) != null)
                .findFirst().orElseThrow();
        SkillTree.registerType(new SkillType.Builder("swap_notable", "swap_notable", "a.png", SkillTier.NOTABLE)
                .effects(List.of(new SkillTypeEffect(swap, 1f))).build());
        SkillNode silencedSwap = node("near_swap", "swap_notable", 150f, 0f);
        SkillNode farSwap = node("far_swap", "swap_notable", 5000f, 300f);
        ShipFacts frigate = ShipFactsFixture.of(HullSize.FRIGATE, ShieldType.FRONT).baseArmor(100f).build();
        ShipSkillData silenced = shipWith(MEEK, silencedSwap);
        ShipSkillData live = shipWith(LEAP, silencedSwap);

        assertTrue(RadiusUniques.of(silenced).silences(silencedSwap.getId()));
        assertNull(NodeEligibility.check(farSwap, null, NodeEligibility.Context.of(silenced, frigate, null, null)));
        assertNotNull(NodeEligibility.check(farSwap, null, NodeEligibility.Context.of(live, frigate, null, null)));
    }
}