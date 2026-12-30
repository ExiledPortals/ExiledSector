package exiledsector.effects;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.persistence.InMemoryTemplateFile;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.persistence.SkillTreeTemplateStore;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.progression.ShipLevelSystem;
import exiledsector.skills.template.SkillTreeTemplate;
import exiledsector.skills.template.TemplateStep;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.small;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TemplateLevelUpTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private FleetMemberAPI member;
    private ShipSkillData shipData;

    @BeforeEach
    void setUp() {
        InMemoryTemplateFile.install(game.settings());

        SkillNode root = node("root", SkillTier.ROOT);
        small("first", "root");
        node("pricey", type("pricey_type", SkillTier.SMALL).itemCost(new SkillItemCost("alpha_core", 1f)).build(), "first");
        small("second", "first");
        small("third", "second");
        node("cargo", type("cargo_type", SkillTier.NOTABLE).tags(List.of(LogisticsNodes.TAG)).build(), "root");

        member = ShipTreeSyncTest.mockMember("planned", true);
        when(member.getHullSpec().getHullSize()).thenReturn(HullSize.FRIGATE);
        shipData = ShipSkillDataManager.get("planned");
        ShipTrees.chooseStartingRoot(shipData, root);
    }

    private void assignTemplate(String... nodeIds) {
        List<TemplateStep> steps = Arrays.stream(nodeIds).map(nodeId -> new TemplateStep(nodeId, null)).toList();
        SkillTreeTemplate template = SkillTreeTemplateStore.save("plan", "root", HullSize.FRIGATE, steps, Map.of(), Set.of());
        SkillTreeTemplateStore.assign("planned", template.id());
    }

    private void levelUp(int levels) {
        ShipLevelSystem.raiseToLevel(shipData, shipData.getLevel() + levels, SkillTree.getAllNodes().values());
    }

    @Test
    void aTemplateSocketTakesItsAnchorFromStorageOnceTheLevelUpAllocatesIt() throws Exception {
        node("socket", SkillTier.SOCKET, "first");
        node("abyss_exit", SkillTier.WORMHOLE_EXIT);
        WormholeAnchorDefinitions.register(new JSONArray().put(new JSONObject().put("id", "wormhole_anchor_abyss").put("volume", "abyss")
                .put("exit_node", "abyss_exit").put("name", "Abyss Wormhole Anchor").put("description", "Opens a wormhole.")));
        Item anchor = ItemStore.get().add(ItemDefinitions.get("wormhole_anchor_abyss"), 1L);
        List<TemplateStep> steps = List.of(new TemplateStep("first", null), new TemplateStep("socket", null));
        SkillTreeTemplate template = SkillTreeTemplateStore.save("plan", "root", HullSize.FRIGATE, steps, Map.of("socket", "wormhole_anchor_abyss"), Set.of());
        SkillTreeTemplateStore.assign("planned", template.id());
        shipData.setAutoAllocateTemplate(true);

        levelUp(2);
        assertEquals(2, TemplateLevelUp.spendFreeAllocations(member));

        assertEquals(anchor.id(), shipData.getSocketedItem("socket"));
    }

    @Test
    void eachLevelUpAllocatesTheNextTemplateNodeForFree() {
        assignTemplate("first", "second", "third");
        shipData.setAutoAllocateTemplate(true);

        levelUp(2);
        assertEquals(2, TemplateLevelUp.spendFreeAllocations(member));

        assertEquals(Set.of("root", "first", "second"), shipData.getAllocatedNodeIds());
        assertTrue(shipData.isFreeNode("first"));
        assertTrue(shipData.isFreeNode("second"));
        assertEquals(0, shipData.getBankedFreeAllocations());
        verify(member).setStatUpdateNeeded(true);
    }

    @Test
    void itemCostNodesAreLeftForThePlayerAndUnusableLevelsStayBanked() {
        assignTemplate("first", "pricey", "second");
        shipData.setAutoAllocateTemplate(true);

        levelUp(3);
        assertEquals(2, TemplateLevelUp.spendFreeAllocations(member));

        assertFalse(shipData.isAllocated("pricey"));
        assertEquals(Set.of("root", "first", "second"), shipData.getAllocatedNodeIds());
        assertEquals(1, shipData.getBankedFreeAllocations());
    }
}
