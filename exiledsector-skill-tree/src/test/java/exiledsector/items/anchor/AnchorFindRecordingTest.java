package exiledsector.items.anchor;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.JanusDevice;
import exiledsector.compat.NightcrossCompat;
import exiledsector.items.drop.SkillTreeLootSource;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.loot.BattleLoot;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.unlock.AnchorFinds;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.RelockedGates;
import exiledsector.skills.unlock.UnlockConditionType;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class AnchorFindRecordingTest {

    private static final String NIGHTCROSS_ANCHOR = "wormhole_anchor_nightcross";
    private static final String HEGEMONY_ANCHOR = "wormhole_anchor_hegemony";
    private static final String NIGHTCROSS = "nightcross";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SectorAPI sector;

    @BeforeEach
    void setUp() throws Exception {
        sector = game.sector();
        game.memory().set(JanusDevice.FLAG, true);
        game.enableMods(NightcrossCompat.MOD_ID);
        NodeGates.register(new JSONObject("{\"gate_found\": {\"anchors\": \"free\", \"unlockConditions\": [{\"type\": \"anchorFound\", \"volume\": \""
                + NIGHTCROSS + "\"}]}}"));

        SkillType exitType = TestTrees.type("wormhole_exit", "Wormhole Exit", SkillTier.WORMHOLE_EXIT).build();
        SkillTree.register(new SkillNode("nightcross_wormhole_1", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of(NIGHTCROSS, "gate_found")));
        SkillTree.register(new SkillNode("hegemony_2", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("hegemony")));
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(anchorRow(NIGHTCROSS_ANCHOR, NIGHTCROSS, "nightcross_wormhole_1").put("drop_factions", "hegemony"))
                .put(anchorRow(HEGEMONY_ANCHOR, "hegemony", "hegemony_2")));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
    }

    private static JSONObject anchorRow(String id, String volume, String exitNode) throws Exception {
        return AnchorRows.row(id, volume, exitNode).put("drop_chance", "1");
    }

    private static ItemData anchor(String definitionId) {
        return ItemData.rolled(ItemDefinitions.get(definitionId), 5L);
    }

    private boolean nightcrossFound() {
        return AnchorFinds.isFound(sector, NIGHTCROSS);
    }

    @Test
    void aFreeAnchorDropsWhileItsGateIsClosedAndDroppingItOpensTheGate() {
        assertTrue(WormholeAnchorDefinitions.obtainable(NIGHTCROSS_ANCHOR, sector));
        assertTrue(WormholeAnchor.inertness(NIGHTCROSS_ANCHOR, sector) == WormholeAnchor.Inertness.GATED);
        BattleLoot battle = new BattleLoot(new Random(3L), new Random(4L));
        battle.setPlayerWon(true);
        Map<String, Float> defeated = battle.state(SkillTreeLootSource.INSTANCE, LinkedHashMap::new);
        defeated.put("hegemony", 100000f);

        for (int attempt = 0; attempt < 20 && !nightcrossFound(); attempt++) {
            SkillTreeLootSource.INSTANCE.addEncounterLoot(battle, mock(CargoAPI.class));
        }

        assertTrue(nightcrossFound());
        assertTrue(WormholeAnchor.inertness(NIGHTCROSS_ANCHOR, sector) == null);
    }

    @Test
    void deliveredBattleLootRecordsTheFindToo() {
        BattleLoot battle = new BattleLoot(new Random(3L), new Random(4L));
        battle.setPlayerWon(true);
        battle.<Map<String, Float>>state(SkillTreeLootSource.INSTANCE, LinkedHashMap::new).put("hegemony", 100000f);
        CargoAPI playerCargo = mock(CargoAPI.class);

        for (int attempt = 0; attempt < 20 && !nightcrossFound(); attempt++) {
            SkillTreeLootSource.INSTANCE.deliverBattleLoot(battle, playerCargo);
        }

        assertTrue(nightcrossFound());
    }

    @Test
    void buyingAnAnchorRecordsItButOtherItemsDoNot() {
        SkillTreeLootSource.INSTANCE.itemsBought(List.of(anchor(HEGEMONY_ANCHOR)));
        assertFalse(nightcrossFound());
        assertTrue(AnchorFinds.isFound(sector, "hegemony"));

        SkillTreeLootSource.INSTANCE.itemsBought(List.of(anchor(NIGHTCROSS_ANCHOR)));
        assertTrue(nightcrossFound());
    }

    @Test
    void showcaseSalvageRecordsTheAnchorsItHandsOut() {
        SkillTreeLootSource.INSTANCE.addShowcaseLoot(mock(CargoAPI.class), null, new Random(3L));

        assertTrue(nightcrossFound());
    }

    @Test
    void aNewFindReopensARelockedGateButAFindOpeningNoGateDoesNot() {
        AnchorFinds.record(sector, NIGHTCROSS, "test");
        RelockedGates.relockOpenGates(sector);
        assertTrue(RelockedGates.isRelocked(sector, UnlockConditionType.ANCHOR_FOUND));

        AnchorFinds.record(sector, "hegemony", "an anchor whose volume has no anchorFound gate");
        assertTrue(RelockedGates.isRelocked(sector, UnlockConditionType.ANCHOR_FOUND));

        AnchorFinds.record(sector, NIGHTCROSS, "found again");
        assertFalse(RelockedGates.isRelocked(sector, UnlockConditionType.ANCHOR_FOUND));
    }
}
