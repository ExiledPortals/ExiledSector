package exiledsector.items.anchor;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.effects.SkillTreeLootSource;
import exiledsector.items.ItemData;
import exiledsector.items.ItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.items.drop.NpcItems;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AnchorObtainabilityTest {

    private static final String HEGEMONY_ANCHOR = "wormhole_anchor_hegemony";
    private static final String ABYSS_ANCHOR = "wormhole_anchor_abyss";
    private static final String NIGHTCROSS_ANCHOR = "wormhole_anchor_nightcross";
    private static final String KESTEVEN_ANCHOR = "wormhole_anchor_kesteven";
    private static final String TRITACHYON_ANCHOR = "wormhole_anchor_tritachyon";
    private static final String BEACON = "wormhole_anchor_exotech";
    private static final String MELODIC_ANCHOR = "wormhole_anchor_melodic";
    private static final String WITHHELD_GATE_FLAG = "$test_abyssOpen";
    private static final String FREE_GATE_FLAG = "$test_nightcrossOpen";
    private static final String EXIT_TYPE_FLAG = "$test_exitTypeOpen";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private MemoryAPI sectorMemory;

    @BeforeEach
    void setUp() throws Exception {
        sectorMemory = game.memory();
        sectorMemory.set(JanusDevice.FLAG, true);
        game.modManager();
        NodeGates.register(new JSONObject("{\"gate_withheld\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + WITHHELD_GATE_FLAG
                + "\"}]}, \"gate_free\": {\"anchors\": \"free\", \"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \"" + FREE_GATE_FLAG + "\"}]}}"));

        SkillType exitType = TestTrees.type("wormhole_exit", "Wormhole Exit", SkillTier.WORMHOLE_EXIT).build();
        SkillType lockedExitType = TestTrees.type("wormhole_exit_locked", "Wormhole Exit", SkillTier.WORMHOLE_EXIT)
                .unlockConditions(List.of(UnlockCondition.memoryFlag(EXIT_TYPE_FLAG))).build();
        for (SkillNode node : List.of(
                exit("hegemony_2", exitType, "hegemony"),
                exit("rat_abyss_wormhole_1", exitType, "abyss", "gate_withheld"),
                exit("nightcross_wormhole_1", exitType, "nightcross", "gate_free"),
                exit("tritachyon_2", lockedExitType, "tritachyon"),
                exit("exoship", exitType, SkillTags.EXOTECH_VOLUME),
                exit("melodic_wormhole_1", exitType, SkillTags.MELODIC_VOLUME))) {
            SkillTree.register(node);
        }
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(anchorRow(HEGEMONY_ANCHOR, "hegemony", "hegemony_2"))
                .put(anchorRow(ABYSS_ANCHOR, "abyss", "rat_abyss_wormhole_1").put("drop_factions", "hegemony"))
                .put(anchorRow(NIGHTCROSS_ANCHOR, "nightcross", "nightcross_wormhole_1").put("drop_factions", "hegemony"))
                .put(anchorRow(KESTEVEN_ANCHOR, "kesteven", "kesteven_wormhole1").put("drop_factions", "hegemony"))
                .put(anchorRow(TRITACHYON_ANCHOR, "tritachyon", "tritachyon_2").put("drop_factions", "hegemony"))
                .put(anchorRow(BEACON, SkillTags.EXOTECH_VOLUME, "exoship").put("drop_factions", "hegemony")
                        .put("unlock", ItemUnlock.RAT_PLAYER_EXOSHIP.id()))
                .put(anchorRow(MELODIC_ANCHOR, SkillTags.MELODIC_VOLUME, "melodic_wormhole_1").put("drop_factions", "hegemony")
                        .put("story_only", "true")));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}, {\"faction\": \"rat_abyssals\", \"volume\": \"abyss\"}]"));
    }

    private static SkillNode exit(String id, SkillType type, String volume, String... gateTags) {
        List<String> tags = new java.util.ArrayList<>(List.of(volume));
        tags.addAll(List.of(gateTags));
        return new SkillNode(id, type, List.of(), 0f, 0f, SkillNodeDecoration.NONE, tags);
    }

    private static JSONObject anchorRow(String id, String volume, String exitNode) throws Exception {
        return AnchorRows.row(id, volume, exitNode).put("drop_chance", "1").put("market_chance", "1");
    }

    private static boolean obtainable(String definitionId) {
        return WormholeAnchorDefinitions.obtainable(definitionId, Global.getSector());
    }

    private static Set<String> droppedIds() {
        Random random = new Random(3L);
        Map<String, Float> defeated = Map.of("hegemony", 10000f);
        Set<String> droppedIds = new HashSet<>();
        for (int battle = 0; battle < 200; battle++) {
            FactionFleetDrops.roll(defeated, defeated, defeated, random, FactionFleetDrops::available)
                    .forEach(item -> droppedIds.add(item.definition().id()));
        }
        return droppedIds;
    }

    private static Set<String> stockedIds() {
        Set<String> stockedIds = new HashSet<>();
        WormholeAnchorDefinitions.rollMarketStock("hegemony", 1f, new Random(3L)).forEach(definition -> stockedIds.add(definition.id()));
        return stockedIds;
    }

    @Test
    void anAnchorIsObtainableOnlyWhenNothingButAFreeGateHoldsItsExit() {
        assertTrue(obtainable(HEGEMONY_ANCHOR));
        assertTrue(obtainable(NIGHTCROSS_ANCHOR));
        assertFalse(obtainable(ABYSS_ANCHOR));
        assertFalse(obtainable(KESTEVEN_ANCHOR));
        assertFalse(obtainable(TRITACHYON_ANCHOR));
        assertFalse(obtainable(BEACON));
        assertEquals(WormholeAnchor.Inertness.GATED, WormholeAnchor.inertness(NIGHTCROSS_ANCHOR, Global.getSector()));
    }

    @Test
    void aWithheldAnchorBecomesObtainableOnceItsGateOpensAndTheExitTypeOnceItUnlocks() {
        sectorMemory.set(WITHHELD_GATE_FLAG, true);
        sectorMemory.set(EXIT_TYPE_FLAG, true);

        assertTrue(obtainable(ABYSS_ANCHOR));
        assertTrue(obtainable(TRITACHYON_ANCHOR));
    }

    @Test
    void battleDropsAndMarketsSkipAWithheldAnchorAndKeepAFreeOne() {
        Set<String> expected = Set.of(HEGEMONY_ANCHOR, NIGHTCROSS_ANCHOR);

        assertEquals(expected, droppedIds());
        assertEquals(expected, stockedIds());

        sectorMemory.set(WITHHELD_GATE_FLAG, true);

        assertTrue(droppedIds().contains(ABYSS_ANCHOR));
        assertTrue(stockedIds().contains(ABYSS_ANCHOR));
    }

    @Test
    void showcaseSalvageOffersOnlyObtainableAnchors() {
        CargoAPI loot = mock(CargoAPI.class);
        ArgumentCaptor<SpecialItemData> added = ArgumentCaptor.forClass(SpecialItemData.class);

        SkillTreeLootSource.INSTANCE.addShowcaseLoot(loot, null, new Random(3L));

        verify(loot, atLeastOnce()).addSpecial(added.capture(), anyFloat());
        Set<String> anchorIds = new HashSet<>();
        added.getAllValues().stream().map(ItemData::of)
                .filter(item -> item != null && item.definition() != null && item.definition().type() == ItemType.WORMHOLE_ANCHOR)
                .forEach(item -> anchorIds.add(item.definition().id()));
        assertEquals(Set.of(HEGEMONY_ANCHOR, NIGHTCROSS_ANCHOR), anchorIds);
    }

    @Test
    void aStoryOnlyAnchorIsNeverObtainableYetOpensItsWormhole() {
        sectorMemory.set(JanusDevice.FLAG, false);

        assertTrue(WormholeAnchorDefinitions.storyOnly(MELODIC_ANCHOR));
        assertFalse(obtainable(MELODIC_ANCHOR));
        assertNull(WormholeAnchor.inertness(MELODIC_ANCHOR, Global.getSector()));
        assertFalse(droppedIds().contains(MELODIC_ANCHOR));
        assertFalse(stockedIds().contains(MELODIC_ANCHOR));
    }

    @Test
    void npcTreesStillTakeTheAnchorOfAGatedVolume() {
        assertNotNull(NpcItems.anchorFor("abyss"));
    }
}
