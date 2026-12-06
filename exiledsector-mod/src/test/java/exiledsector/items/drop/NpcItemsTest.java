package exiledsector.items.drop;

import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemStore;
import exiledsector.items.anchor.AnchorRows;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.testkit.TestGame;
import exiledsector.items.modifier.RolledModifier;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static exiledsector.items.ItemFixtures.SUBROUTINE;
import static exiledsector.items.ItemFixtures.subroutineRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcItemsTest {

    private static final String HEGEMONY_ANCHOR = "wormhole_anchor_hegemony";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray().put(subroutineRow(SUBROUTINE)));
    }

    private static void registerHegemonyAnchor(boolean withExit) throws Exception {
        if (withExit) {
            SkillType exitType = new SkillType.Builder("wormhole_exit", "exit", "a.png", SkillTier.WORMHOLE_EXIT).build();
            SkillTree.registerType(exitType);
            SkillTree.register(new SkillNode("hegemony_2", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("hegemony")));
        }
        WormholeAnchorDefinitions.register(new JSONArray().put(AnchorRows.row(HEGEMONY_ANCHOR, "hegemony", "hegemony_2")));
    }

    @Test
    void anIdCarriesTheDefinitionAndSeedAndRejectsAnythingElse() {
        String id = NpcItems.id(SUBROUTINE, -7L);

        assertTrue(NpcItems.isNpcId(id));
        assertEquals(new ItemData(SUBROUTINE, -7L), NpcItems.item(id));
        assertFalse(NpcItems.isNpcId("socketable_3"));
        assertNull(NpcItems.item("npc:missing_seed"));
        assertNull(NpcItems.item("npc:x/not_a_number"));
        assertNull(NpcItems.item(null));
    }

    @Test
    void aPreviewRollsTheSameEffectsAsTheItemWouldOnceOwned() {
        String id = NpcItems.id(SUBROUTINE, 99L);

        Item preview = ItemStore.lookup(id);
        Item owned = ItemStore.get().add(ItemDefinitions.get(SUBROUTINE), 99L);

        assertNotNull(preview);
        assertEquals(RolledModifier.lines(owned.explicits()), RolledModifier.lines(preview.explicits()));
        assertSame(preview, ItemStore.lookup(id));
        assertNull(ItemStore.lookup(NpcItems.id("removed_definition", 1L)));
    }

    @Test
    void aVolumesAnchorIsTheSameShortIdOnEveryShip() throws Exception {
        registerHegemonyAnchor(true);

        String anchorId = NpcItems.anchorFor("hegemony");

        assertEquals(NpcItems.id(HEGEMONY_ANCHOR, 0L), anchorId);
        assertTrue(NpcItems.isAnchor(anchorId));
        assertFalse(NpcItems.isAnchor(NpcItems.id(SUBROUTINE, 0L)));
        assertNull(NpcItems.anchorFor("tritachyon"));
        assertNull(NpcItems.anchorFor(null));
    }

    @Test
    void aVolumeThatIsOffHasNoAnchor() throws Exception {
        registerHegemonyAnchor(false);

        assertNull(NpcItems.anchorFor("hegemony"));
    }

    @Test
    void unsocketingEverythingLeavesOnlyThePlayersOwnItems() {
        SkillType sectionKind = TestTrees.registered(TestTrees.type("socket", SkillTier.SOCKET).build());
        TestTrees.node("root", TestTrees.registered(TestTrees.type("root_type", SkillTier.ROOT).build()));
        TestTrees.node("socket_a", sectionKind, "root");
        TestTrees.node("socket_b", sectionKind, "root");
        ShipSkillData data = NpcTreeRoots.rootedTree(SkillTree.get("root"), 2);
        ShipTrees.allocate(data, SkillTree.get("socket_a"), 1);
        ShipTrees.allocate(data, SkillTree.get("socket_b"), 1);
        data.socketItem("socket_a", NpcItems.id(HEGEMONY_ANCHOR, 0L));
        data.socketItem("socket_b", "socketable_7");

        assertEquals(List.of("socket_a"), NpcItems.unsocketAll(data));
        assertEquals(Map.of("socket_b", "socketable_7"), data.getSocketedItems());
    }
}
