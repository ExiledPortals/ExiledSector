package exiledsector.compat;

import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.tags.VolumeToggles;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RandomAssortmentVolumesWithoutRatTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        when(game.settings().getCommoditySpec(anyString())).thenAnswer(invocation ->
                ((String) invocation.getArgument(0)).startsWith("rat_") ? null : mock(CommoditySpecAPI.class));
        game.memory().set("$playerCanUseGates", true);

        RealSkillData.load();
        NodeGates.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeGates.DATA_PATH)));
    }

    private static List<SkillNode> ratVolumeNodes() {
        List<SkillNode> nodes = new ArrayList<>();
        for (SkillNode node : SkillTree.getAllNodes().values()) {
            boolean inVolume = VolumeToggles.RANDOM_ASSORTMENT_VOLUMES.contains(node.getVolume());
            SkillNode paired = node.getPairedNodeId() == null ? null : SkillTree.get(node.getPairedNodeId());
            boolean leadsIn = paired != null && VolumeToggles.RANDOM_ASSORTMENT_VOLUMES.contains(paired.getVolume());
            if (inVolume || leadsIn) {
                nodes.add(node);
            }
        }
        return nodes;
    }

    @Test
    void noRatVolumeNodeIsLockedOrHiddenWithoutRat() {
        List<String> blocked = ratVolumeNodes().stream()
                .filter(node -> SkillTypeUnlockStatus.isLocked(node.getType(), null) || NodeGates.isLocked(node, null))
                .map(SkillNode::getId).toList();

        assertTrue(blocked.isEmpty(), "Locked without RAT: " + blocked);
        assertTrue(ratVolumeNodes().size() > 30);
    }

    @Test
    void abyssalMatterCostsAreWaivedWithoutRat() {
        List<String> stillCosting = ratVolumeNodes().stream()
                .filter(node -> node.getType().getItemCost() != null)
                .map(SkillNode::getId).toList();

        assertTrue(stillCosting.isEmpty(), "Costs a commodity that doesn't exist: " + stillCosting);
    }

    @Test
    void noRatVolumeTooltipShowsARawRatId() {
        List<String> leaks = new ArrayList<>();
        for (SkillNode node : ratVolumeNodes()) {
            for (HullSize hullSize : new HullSize[]{null, HullSize.FRIGATE, HullSize.CAPITAL_SHIP}) {
                for (DescriptionLine line : SkillNode.describeMechanics(node.getType(), hullSize).all()) {
                    if (line.text().plain().contains("rat_")) {
                        leaks.add(node.getId() + " (" + hullSize + "): " + line.text().plain());
                    }
                }
            }
        }

        assertTrue(leaks.isEmpty(), "Tooltips mentioning raw RAT ids: " + leaks);
    }
}
