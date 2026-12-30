package exiledsector.effects;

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
import exiledsector.items.anchor.AnchorRows;
import exiledsector.items.anchor.JanusDevice;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
}
