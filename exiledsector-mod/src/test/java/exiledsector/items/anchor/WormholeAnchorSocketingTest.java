package exiledsector.items.anchor;

import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.skills.AnchorLinks;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WormholeAnchorSocketingTest {

    private static final String HEGEMONY_ANCHOR = "wormhole_anchor_hegemony";
    private static final String ABYSS_ANCHOR = "wormhole_anchor_abyss";
    private static final String KESTEVEN_ANCHOR = "wormhole_anchor_kesteven";
    private static final String GATE_TAG = "gate_test";
    private static final String GATE_FLAG = "$test_abyssOpen";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final Map<String, Item> itemsById = new HashMap<>();
    private SkillNode root;
    private SkillNode socket;
    private SkillNode secondSocket;

    @BeforeEach
    void setUp() throws Exception {
        game.memory().set(JanusDevice.FLAG, true);
        NodeGates.register(new JSONObject("{\"" + GATE_TAG + "\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + GATE_FLAG + "\"}]}}"));

        SkillType exitType = new SkillType.Builder("wormhole_exit", "Wormhole Exit", "", SkillTier.WORMHOLE_EXIT).build();
        SkillType sectionKind = new SkillType.Builder("socket", "Socket", "", SkillTier.SOCKET).build();
        root = new SkillNode("root", new SkillType.Builder("root_type", "Root", "", SkillTier.ROOT).build(), List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of());
        socket = new SkillNode("socket", sectionKind, List.of("root"), 0f, 0f, SkillNodeDecoration.NONE, List.of("core"));
        secondSocket = new SkillNode("socket_b", sectionKind, List.of("root"), 0f, 0f, SkillNodeDecoration.NONE, List.of("core"));
        for (SkillNode node : List.of(root, socket, secondSocket,
                new SkillNode("hegemony_2", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("hegemony")),
                new SkillNode("rat_abyss_wormhole_1", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("abyss", GATE_TAG)))) {
            SkillTree.register(node);
        }
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2").put("drop_chance", "0.5"))
                .put(AnchorRows.row(ABYSS_ANCHOR, "abyss", "rat_abyss_wormhole_1")
                        .put("drop_factions", "rat_abyssals;rat_abyssals_deep").put("drop_chance", "0.1"))
                .put(AnchorRows.row(KESTEVEN_ANCHOR, "kesteven", "kesteven_wormhole1").put("drop_factions", "kesteven")
                        .put("drop_chance", "0.2")));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return itemsById.get(socketedItemId) instanceof WormholeAnchor anchor ? anchor.linkedExitNodeId() : null;
            }

            @Override
            public boolean canOpen(String socketedItemId) {
                return itemsById.get(socketedItemId) instanceof WormholeAnchor anchor && anchor.canOpen(game.sector());
            }

            @Override
            public int revision() {
                return 0;
            }
        });
    }

    private WormholeAnchor anchor(String definitionId, String itemId) {
        WormholeAnchor anchor = (WormholeAnchor) ItemData.rolled(ItemDefinitions.get(definitionId), 5L).create(itemId);
        itemsById.put(itemId, anchor);
        return anchor;
    }

    private ShipSkillData shipWithSocket() {
        ShipSkillData data = new ShipSkillData();
        ShipTrees.chooseStartingRoot(data, root);
        ShipTrees.allocate(data, socket, 1);
        return data;
    }

    @Test
    void anAnchorLinksWhileItsVolumeIsOnButOnlyOpensOnceItsGateIsMet() {
        WormholeAnchor hegemony = anchor(HEGEMONY_ANCHOR, "socketable_1");
        WormholeAnchor abyss = anchor(ABYSS_ANCHOR, "socketable_2");
        WormholeAnchor kesteven = anchor(KESTEVEN_ANCHOR, "socketable_3");

        assertTrue(hegemony.canOpen(game.sector()));
        assertEquals("rat_abyss_wormhole_1", abyss.linkedExitNodeId());
        assertEquals(WormholeAnchor.Inertness.GATED, abyss.inertness(game.sector()));
        assertFalse(abyss.canOpen(game.sector()));
        assertNull(kesteven.linkedExitNodeId());
        assertEquals(WormholeAnchor.Inertness.VOLUME_OFF, kesteven.inertness(game.sector()));

        game.memory().set(GATE_FLAG, true);

        assertTrue(abyss.canOpen(game.sector()));
    }

    @Test
    void theLoadSweepKeepsTheFirstAnchorPerVolumeBySocketId() {
        ItemStore store = new ItemStore();
        Item first = store.add(ItemDefinitions.get(HEGEMONY_ANCHOR), 1L);
        Item second = store.add(ItemDefinitions.get(HEGEMONY_ANCHOR), 2L);
        store.add(ItemDefinitions.get(ABYSS_ANCHOR), 3L);
        ShipSkillData data = shipWithSocket();
        ShipTrees.allocate(data, secondSocket, 1);
        data.socketItem("socket_b", first.id());
        data.socketItem("socket", second.id());

        List<Item> returned = WormholeAnchorSocketLimits.unsocketExtras(Map.of("ship", data), store);

        assertEquals(List.of(first), returned);
        assertEquals(second.id(), data.getSocketedItem("socket"));
        assertNull(data.getSocketedItem("socket_b"));
    }
}
