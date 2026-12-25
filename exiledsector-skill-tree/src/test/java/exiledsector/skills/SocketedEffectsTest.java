package exiledsector.skills;

import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemStore;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.testkit.TestGame;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.allocation.AllocatedSkillEffects;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static exiledsector.skills.TestTrees.node;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocketedEffectsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SkillNode socket;

    @BeforeEach
    void setUp() throws Exception {
        socket = node("socket", SkillTier.SOCKET);
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "chip").put("kind", "UNIQUE").put("unique", "true")));
    }

    @Test
    void anInstalledItemsEffectsFlowThroughItsSocketNode() {
        Item item = ItemStore.get().add(new ItemData("chip", 4L, List.of(RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("HULL_MULT", 5f))), null));
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, socket, 3);
        AllocatedNode allocated = AllocatedNode.of(data).get(0);
        assertTrue(AllocatedSkillEffects.treeEffects(data, allocated, null).isEmpty());

        data.socketItem("socket", item.id());

        assertEquals(item.skillEffects(), AllocatedSkillEffects.treeEffects(data, allocated, null));
        assertEquals(item.skillEffects().stream().map(SkillTypeEffect::effect).toList(), AllocatedSkillEffects.forData(data, null));
    }

    @Test
    void aUniqueSubroutineAppliesItsLinesOnlyWhileSocketedInAnAllocatedSocket() throws Exception {
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "relic").put("kind", "UNIQUE").put("unique", "true")
                .put("lines", "HULL_MULT:5:5; TOP_SPEED_PERCENT:-4:-4").put("source", "faction:pirates")));
        Item relic = ItemStore.get().add(ItemData.rolled(ItemDefinitions.get("relic"), 9L));
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, socket, 3);

        assertTrue(AllocatedSkillEffects.forData(data, null).isEmpty());

        data.socketItem("socket", relic.id());
        List<SkillTypeEffect> applied = AllocatedSkillEffects.treeEffects(data, AllocatedNode.of(data).get(0), null);

        assertEquals(List.of("HULL_MULT", "TOP_SPEED_PERCENT"), applied.stream().map(effect -> effect.effect().name()).toList());
        assertEquals(List.of(5f, -4f), applied.stream().map(SkillTypeEffect::magnitude).toList());

        ShipTrees.deallocate(data, socket);

        assertTrue(AllocatedSkillEffects.forData(data, null).isEmpty());
    }

    @Test
    void aDestroyedItemNoLongerContributesAnything() {
        Item item = ItemStore.get().add(new ItemData("chip", 4L, List.of(RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("HULL_MULT", 5f))), null));
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, socket, 3);
        data.socketItem("socket", item.id());

        ItemStore.get().remove(item);

        assertTrue(AllocatedSkillEffects.treeEffects(data, AllocatedNode.of(data).get(0), null).isEmpty());
    }
}
