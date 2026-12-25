package exiledsector.items.subroutine;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.StyledText;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.allocation.AllocatedSkillEffects;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RootConduitsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SkillNode root;
    private SkillNode socket;
    private SkillNode shortcut;
    private final List<SkillNode> chain = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        SkillTree.registerType(new SkillType.Builder("root_type", "Root", "a.png", SkillTier.ROOT).build());
        SkillTree.registerType(new SkillType.Builder("small_type", "Small", "a.png", SkillTier.SMALL).build());
        SkillTree.registerType(new SkillType.Builder("socket_type", "Socket", "a.png", SkillTier.SOCKET).build());
        root = node("root", "root_type", List.of());
        String previous = root.getId();
        for (int index = 0; index < 6; index++) {
            SkillNode link = node("link_" + index, "small_type", List.of(previous));
            chain.add(link);
            previous = link.getId();
        }
        shortcut = node("shortcut", "small_type", List.of(root.getId()));
        socket = node("socket", "socket_type", List.of(previous, shortcut.getId()));
        TestItemRows.register(new JSONArray().put(ItemFixtures.subroutineRow("conduit", SubroutineKind.ROOT_CONDUIT)));
    }

    private static SkillNode node(String id, String typeId, List<String> connections) {
        SkillNode node = new SkillNode(id, SkillTree.getType(typeId), connections, 0f, 0f, SkillNodeDecoration.NONE, List.of());
        SkillTree.register(node);
        return node;
    }

    private ShipSkillData shipWithConduit(Item conduit, List<SkillNode> route) {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        route.forEach(link -> ShipTrees.allocate(data, link, 0));
        ShipTrees.allocate(data, socket, 0);
        data.socketItem(socket.getId(), conduit.id());
        return data;
    }

    private static Subroutine rolledConduit() {
        return (Subroutine) ItemStore.get().add(ItemData.rolled(ItemDefinitions.get("conduit"), 9L));
    }

    @Test
    void aConduitIsBornCorruptedWithOneFrozenAffinityAndCountsTheAllocatedRouteNotTheShortestOne() {
        Subroutine conduit = rolledConduit();
        ShipSkillData data = shipWithConduit(conduit, chain);

        RootConduits.Conduit found = RootConduits.of(data);

        assertTrue(conduit.corrupted());
        assertEquals(ItemRarity.UNIQUE, conduit.rarity());
        assertEquals(conduit.conduitAffinity(), found.affinity());
        assertEquals(8, found.path().size());
        assertEquals(6, found.nodesBetween());
        assertEquals(6 * RootConduits.AFFINITY_PER_NODE, found.affinityGranted(), 1e-4f);
        assertTrue(found.connectorKeys().contains(SkillTree.curveKey("link_5", "socket")));
        assertFalse(found.path().contains(shortcut.getId()));
        assertEquals(Set.copyOf(found.path()).size(), found.path().size());
        assertTrue(found.path() == RootConduits.of(data).path());
    }

    @Test
    void theConduitAffinityLineIsAnExplicitLineNotADetailLine() {
        Subroutine conduit = rolledConduit();

        List<String> explicitLines = conduit.effectLines(false).stream().map(StyledText::plain).toList();

        assertEquals(1, explicitLines.size(), explicitLines.toString());
        assertTrue(explicitLines.get(0).startsWith("Grants +"), explicitLines.toString());
        assertTrue(conduit.headerLines().stream().map(StyledText::plain).noneMatch(line -> line.startsWith("Grants +")));
        assertEquals(List.of(), conduit.kindLines());
    }

    @Test
    void theSocketGrantsTheConduitAffinityAndAShipWithoutOneGetsNothing() {
        Subroutine conduit = rolledConduit();
        ShipSkillData data = shipWithConduit(conduit, chain);

        float granted = AllocatedSkillEffects.treeEffects(data, AllocatedNode.of(data), HullSize.CRUISER).stream()
                .filter(effect -> effect.effect() == conduit.conduitAffinity()).map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);

        assertEquals(6 * RootConduits.AFFINITY_PER_NODE, granted, 1e-4f);
        assertNull(RootConduits.of(new ShipSkillData()));
    }

    @Test
    void theRouteFollowsTheAllocationAndASocketItDoesNotReachGrantsNothing() {
        RootConduits.Conduit viaShortcut = RootConduits.of(shipWithConduit(rolledConduit(), List.of(shortcut)));
        RootConduits.Conduit unreached = RootConduits.of(shipWithConduit(rolledConduit(), chain.subList(0, 3)));

        assertEquals(List.of("socket", "shortcut", "root"), viaShortcut.path());
        assertEquals(RootConduits.AFFINITY_PER_NODE, viaShortcut.affinityGranted(), 1e-4f);
        assertEquals(List.of(), unreached.path());
        assertEquals(0f, unreached.affinityGranted(), 1e-4f);
    }
}
