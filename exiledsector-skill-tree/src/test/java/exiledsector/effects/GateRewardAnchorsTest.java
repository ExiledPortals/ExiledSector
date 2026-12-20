package exiledsector.effects;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.compat.NightcrossCompat;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.anchor.AnchorRows;
import exiledsector.items.anchor.JanusDevice;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.loot.BattleEngagement;
import exiledsector.loot.BattleLoot;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class GateRewardAnchorsTest {

    private static final String ABYSS_GATE = "gate_singularity_defeated";
    private static final String EXISTENTIAL_THREAT_GATE = "gate_existential_threat_defeated";
    private static final String ABYSS_ANCHOR = "wormhole_anchor_abyss";
    private static final String STARGAZER_ANCHOR = "wormhole_anchor_stargazer";

    @RegisterExtension
    final TestGame game = new TestGame();

    private SectorAPI sector;
    private CargoAPI playerCargo;

    @BeforeEach
    void setUp() throws Exception {
        sector = game.sector();
        playerCargo = game.cargo();
        game.memory().set(JanusDevice.FLAG, true);
        when(sector.getSeedString()).thenReturn("seed");
        game.enableMods(NightcrossCompat.MOD_ID);
        NodeGates.register(new JSONObject("{\"" + ABYSS_GATE + "\": {\"rewardAnchor\": true, \"unlockConditions\": [{\"type\": \"ratSingularityDefeated\"}]},"
                + " \"" + EXISTENTIAL_THREAT_GATE + "\": {\"rewardAnchor\": true, \"unlockConditions\": [{\"type\": \"nightcrossExistentialThreatDefeated\"}]}}"));

        SkillType exitType = new SkillType.Builder("wormhole_exit", "Wormhole Exit", "", SkillTier.WORMHOLE_EXIT).build();
        SkillTree.register(new SkillNode("rat_abyss_wormhole_1", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("abyss", ABYSS_GATE)));
        SkillTree.register(new SkillNode("stargazer_wormhole_1", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("stargazer", EXISTENTIAL_THREAT_GATE)));
        WormholeAnchorDefinitions.register(new JSONArray()
                .put(AnchorRows.row(ABYSS_ANCHOR, "abyss", "rat_abyss_wormhole_1"))
                .put(AnchorRows.row(STARGAZER_ANCHOR, "stargazer", "stargazer_wormhole_1")));
    }

    private static FleetMemberAPI member(String hullId) {
        return TestMember.member().hullId(hullId).build();
    }

    private static BattleLoot wonBattle() {
        BattleLoot battle = new BattleLoot(new Random(3L), new Random(4L));
        battle.setPlayerWon(true);
        return battle;
    }

    private static List<String> ids(List<ItemData> items) {
        return items.stream().map(ItemData::definitionId).toList();
    }

    private BattleEngagement engagementLosing(List<FleetMemberAPI> lost, CampaignFleetAPI sourceFleet) {
        BattleAPI battle = mock(BattleAPI.class);
        lost.forEach(member -> when(battle.getSourceFleet(member)).thenReturn(sourceFleet));
        return new BattleEngagement(battle, 1f, 100f, lost);
    }

    private static CampaignFleetAPI fleet(boolean existentialThreat, List<FleetMemberAPI> members) {
        MemoryAPI fleetMemory = new Memory();
        if (existentialThreat) {
            fleetMemory.set("$SDFStargazerLunarFleet", true);
        }
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(fleetMemory);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(new ArrayList<>(members));
        when(fleet.getFleetData()).thenReturn(fleetData);
        return fleet;
    }

    @Test
    void theBattleThatKillsTheGenesisHandsOutExactlyOneAbyssAnchorOncePerSave() {
        FleetMemberAPI genesis = member("rat_genesis");
        BattleLoot battle = wonBattle();
        GateRewardAnchors.recordEngagement(battle, engagementLosing(List.of(genesis), fleet(false, List.of(genesis))));

        assertEquals(List.of(ABYSS_ANCHOR), ids(GateRewardAnchors.claim(battle, List.of(), sector)));
        assertEquals(List.of(), ids(GateRewardAnchors.claim(battle, List.of(), sector)));

        BattleLoot rematch = wonBattle();
        GateRewardAnchors.recordEngagement(rematch, engagementLosing(List.of(genesis), fleet(false, List.of(genesis))));
        assertEquals(List.of(), ids(GateRewardAnchors.claim(rematch, List.of(), sector)));
    }

    @Test
    void noRewardIsAddedWhenTheBattlesOwnRollAlreadyDroppedOne() {
        FleetMemberAPI genesis = member("rat_genesis");
        BattleLoot battle = wonBattle();
        GateRewardAnchors.recordEngagement(battle, engagementLosing(List.of(genesis), fleet(false, List.of(genesis))));
        ItemData rolled = ItemData.rolled(ItemDefinitions.get(ABYSS_ANCHOR), 9L);

        assertEquals(List.of(), ids(GateRewardAnchors.claim(battle, List.of(rolled), sector)));
        assertTrue(GateRewardAnchors.granted(sector, ABYSS_GATE));
    }

    @Test
    void onlyBeatingTheWholeExistentialThreatEarnsTheStargazerAnchor() {
        FleetMemberAPI flagship = member("na_macula");
        FleetMemberAPI escort = member("na_escort");
        CampaignFleetAPI existentialThreat = fleet(true, List.of(flagship, escort));

        BattleLoot partial = wonBattle();
        GateRewardAnchors.recordEngagement(partial, engagementLosing(List.of(flagship), existentialThreat));
        assertEquals(List.of(), ids(GateRewardAnchors.claim(partial, List.of(), sector)));

        BattleLoot whole = wonBattle();
        GateRewardAnchors.recordEngagement(whole, engagementLosing(List.of(flagship, escort), existentialThreat));
        assertEquals(List.of(STARGAZER_ANCHOR), ids(GateRewardAnchors.claim(whole, List.of(), sector)));
    }

    @Test
    void aBossBeatenWhileItsVolumeIsOffKeepsItsRewardForWhenTheVolumeComesBack() {
        SkillTree.clearNodes();
        FleetMemberAPI genesis = member("rat_genesis");
        BattleLoot battle = wonBattle();
        GateRewardAnchors.recordEngagement(battle, engagementLosing(List.of(genesis), fleet(false, List.of(genesis))));

        assertEquals(List.of(), ids(GateRewardAnchors.claim(battle, List.of(), sector)));
        assertFalse(GateRewardAnchors.granted(sector, ABYSS_GATE));
    }

    @Test
    void aLostBattleEarnsNothing() {
        FleetMemberAPI genesis = member("rat_genesis");
        BattleLoot lost = new BattleLoot(new Random(3L), new Random(4L));
        GateRewardAnchors.recordEngagement(lost, engagementLosing(List.of(genesis), fleet(false, List.of(genesis))));

        assertEquals(List.of(), ids(GateRewardAnchors.claim(lost, List.of(), sector)));
    }

    @Test
    void aGateThatOpensWithoutAMarkedBattleGrantsItsAnchorToCargoOnce() {
        GateRewardAnchors.grantMissed(sector);
        verify(playerCargo, never()).addSpecial(any(), anyFloat());

        game.memory().set("$na_defeated_macula", true);
        GateRewardAnchors.grantMissed(sector);
        GateRewardAnchors.grantMissed(sector);

        ArgumentCaptor<SpecialItemData> granted = ArgumentCaptor.forClass(SpecialItemData.class);
        verify(playerCargo).addSpecial(granted.capture(), anyFloat());
        assertEquals(STARGAZER_ANCHOR, ItemData.of(granted.getValue()).definitionId());
    }

    @Test
    void aGateWhoseModIsMissingNeverGrantsAFallbackAnchor() {
        when(game.modManager().isModEnabled(NightcrossCompat.MOD_ID)).thenReturn(false);

        GateRewardAnchors.grantMissed(sector);

        verify(playerCargo, never()).addSpecial(any(), anyFloat());
    }

    @Test
    void savesThatAlreadyBeatTheBossGetNoRewardAfterTheUpdate() {
        game.memory().set("$na_defeated_macula", true);

        GateRewardAnchors.markOpenGatesGrantedOnce(sector);
        GateRewardAnchors.grantMissed(sector);

        verify(playerCargo, never()).addSpecial(any(), anyFloat());
        assertTrue(GateRewardAnchors.granted(sector, EXISTENTIAL_THREAT_GATE));
    }

    @Test
    void aGateWhoseModWasMissingAtTheUpdateStillGrantsOnceTheModIsAddedAndTheBossBeaten() {
        when(game.modManager().isModEnabled(NightcrossCompat.MOD_ID)).thenReturn(false);
        GateRewardAnchors.markOpenGatesGrantedOnce(sector);
        assertFalse(GateRewardAnchors.granted(sector, EXISTENTIAL_THREAT_GATE));

        when(game.modManager().isModEnabled(NightcrossCompat.MOD_ID)).thenReturn(true);
        game.memory().set("$na_defeated_macula", true);
        GateRewardAnchors.grantMissed(sector);

        verify(playerCargo).addSpecial(any(), anyFloat());
    }

    @Test
    void withTheSkillTreeOffNoMissedRewardIsGrantedOrSpent() {
        game.memory().set("$na_defeated_macula", true);
        SkillTreeSetting.setEnabledForTests(false);

        GateRewardAnchors.grantMissed(sector);

        verify(playerCargo, never()).addSpecial(any(), anyFloat());
        assertFalse(GateRewardAnchors.granted(sector, EXISTENTIAL_THREAT_GATE));
    }
}
