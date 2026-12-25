package exiledsector.items.anchor;

import com.fs.starfarer.api.Global;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.custody.TreeSocketCustody;
import exiledsector.skills.shiptree.AnchorLinks;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.TestTrees;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocketedAnchorReleaseTest {

    private static final String HEGEMONY_ANCHOR = "wormhole_anchor_hegemony";
    private static final String PIRATE_ANCHOR = "wormhole_anchor_pirate";

    @RegisterExtension
    final TestGame game = new TestGame();

    private SkillNode root;
    private SkillNode coreNode;
    private SkillNode socket;
    private SkillNode stableLocation;
    private SkillNode hegemonyVolumeNode;
    private SkillNode pirateVolumeNode;

    @BeforeEach
    void setUp() throws Exception {
        game.sector();
        root = register("root", SkillTier.ROOT, "core");
        coreNode = register("core_a", SkillTier.SMALL, "core", "root", "socket", "stable");
        socket = register("socket", SkillTier.SOCKET, "core", "core_a");
        stableLocation = register("stable", SkillTier.STABLE_LOCATION, "core", "core_a");
        register("hegemony_exit", SkillTier.WORMHOLE_EXIT, "hegemony", "hegemony_a");
        hegemonyVolumeNode = register("hegemony_a", SkillTier.SMALL, "hegemony", "hegemony_exit");
        register("pirate_exit", SkillTier.WORMHOLE_EXIT, "pirate", "pirate_a");
        pirateVolumeNode = register("pirate_a", SkillTier.SMALL, "pirate", "pirate_exit");
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_exit"))
                .put(AnchorRows.row(PIRATE_ANCHOR, "pirate", "pirate_exit")));
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return ItemStore.lookup(socketedItemId) instanceof WormholeAnchor anchor ? anchor.linkedExitNodeId() : null;
            }

            @Override
            public boolean canOpen(String socketedItemId) {
                return ItemStore.lookup(socketedItemId) instanceof WormholeAnchor;
            }

            @Override
            public int revision() {
                return 0;
            }
        });
    }

    private static SkillNode register(String id, SkillTier tier, String volume, String... connectedTo) {
        SkillNode node = new SkillNode(id, TestTrees.type(id + "_type", tier).build(), List.of(connectedTo), 0f, 0f, SkillNodeDecoration.NONE,
                List.of(volume));
        SkillTree.register(node);
        return node;
    }

    private static Item stored(String definitionId) {
        return ItemStore.get().add(ItemDefinitions.get(definitionId), 5L);
    }

    private ShipSkillData shipWithBothVolumesOpen(Item socketAnchor, Item stableLocationAnchor) {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, coreNode, 1);
        ShipTrees.allocate(data, socket, 1);
        ShipTrees.allocate(data, stableLocation, 1);
        data.socketItem(socket.getId(), socketAnchor.id());
        data.socketItem(stableLocation.getId(), stableLocationAnchor.id());
        ShipTrees.openAnchorWormholes(data, 100);
        ShipTrees.allocate(data, hegemonyVolumeNode, 1);
        ShipTrees.allocate(data, pirateVolumeNode, 1);
        return data;
    }

    @Test
    void anAnchorInASocketReturnsToStorageAndItsWormholeClosesWhileOneInAStableLocationStays() {
        Item socketAnchor = stored(HEGEMONY_ANCHOR);
        Item stableLocationAnchor = stored(PIRATE_ANCHOR);
        ShipSkillData data = shipWithBothVolumesOpen(socketAnchor, stableLocationAnchor);
        assertTrue(data.isAllocated("hegemony_exit") && data.isAllocated("hegemony_a"));

        SocketedAnchorRelease.releaseOnce(Global.getSector(), Map.of("ship", data));

        assertNull(data.getSocketedItem("socket"));
        assertEquals(stableLocationAnchor.id(), data.getSocketedItem("stable"));
        assertFalse(data.isAllocated("hegemony_exit"));
        assertFalse(data.isAllocated("hegemony_a"));
        assertTrue(data.getAllocatedNodeIds().containsAll(Set.of("socket", "stable", "pirate_exit", "pirate_a")));
    }

    @Test
    void theEveryLoadMisfitReturnLeavesAMisplacedAnchorToTheReleaseThatClosesItsWormhole() {
        Item socketAnchor = stored(HEGEMONY_ANCHOR);
        ShipSkillData data = shipWithBothVolumesOpen(socketAnchor, stored(PIRATE_ANCHOR));

        assertEquals(List.of(), TreeSocketCustody.INSTANCE.returnMisfits(data, ItemStore.get()));
        assertEquals(socketAnchor.id(), data.getSocketedItem("socket"));
        assertTrue(data.isAllocated("hegemony_exit"));

        SocketedAnchorRelease.releaseOnce(Global.getSector(), Map.of("ship", data));

        assertNull(data.getSocketedItem("socket"));
        assertFalse(data.isAllocated("hegemony_exit"));
    }

    @Test
    void theReleaseRunsOncePerSave() {
        Item firstAnchor = stored(HEGEMONY_ANCHOR);
        SocketedAnchorRelease.releaseOnce(Global.getSector(), Map.of());
        ShipSkillData data = shipWithBothVolumesOpen(firstAnchor, stored(PIRATE_ANCHOR));

        SocketedAnchorRelease.releaseOnce(Global.getSector(), Map.of("ship", data));

        assertEquals(firstAnchor.id(), data.getSocketedItem("socket"));
        assertTrue(Boolean.TRUE.equals(Global.getSector().getPersistentData().get(SocketedAnchorRelease.DONE_KEY)));
    }
}
