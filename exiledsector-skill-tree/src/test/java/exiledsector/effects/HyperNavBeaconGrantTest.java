package exiledsector.effects;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.compat.RandomAssortmentCompat;
import exiledsector.items.ItemData;
import exiledsector.items.anchor.AnchorRows;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.unlock.AnchorFinds;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class HyperNavBeaconGrantTest {

    private static final String BEACON_ID = "wormhole_anchor_exotech";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SectorAPI sector;
    private CargoAPI playerCargo;

    @BeforeEach
    void setUp() throws Exception {
        sector = game.sector();
        playerCargo = game.cargo();
        when(sector.getSeedString()).thenReturn("seed");
        game.enableMods(RandomAssortmentCompat.MOD_ID);
        NodeGates.register(new JSONObject("{\"gate_exoship_found\": {\"unlockConditions\": [{\"type\": \"anchorFound\", \"volume\": \""
                + SkillTags.EXOTECH_VOLUME + "\"}]}}"));
        SkillType exitType = TestTrees.type("wormhole_exit", "Wormhole Exit", SkillTier.WORMHOLE_EXIT).build();
        SkillTree.register(new SkillNode("rat_exotech", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE,
                List.of(SkillTags.EXOTECH_VOLUME, "gate_exoship_found")));
        WormholeAnchorDefinitions.register(new JSONArray().put(AnchorRows.row(BEACON_ID, SkillTags.EXOTECH_VOLUME, "rat_exotech")));
    }

    @Test
    void theBeaconGrantRecordsTheFindSoItsGateOpensWithoutReloading() {
        assertFalse(AnchorFinds.isFound(sector, SkillTags.EXOTECH_VOLUME));

        assertTrue(HyperNavBeaconGrant.grantOnce(sector));
        assertFalse(HyperNavBeaconGrant.grantOnce(sector));

        ArgumentCaptor<SpecialItemData> beacon = ArgumentCaptor.forClass(SpecialItemData.class);
        verify(playerCargo, times(1)).addSpecial(beacon.capture(), anyFloat());
        assertEquals(BEACON_ID, ItemData.of(beacon.getValue()).definitionId());
        assertTrue(AnchorFinds.isFound(sector, SkillTags.EXOTECH_VOLUME));
    }
}
