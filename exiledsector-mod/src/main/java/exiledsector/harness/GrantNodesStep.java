package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.ShipTreeSync;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;

import java.util.ArrayList;
import java.util.List;

final class GrantNodesStep extends CampaignStep {

    private final String shipSelector;
    private final List<String> nodeIds;

    GrantNodesStep(String shipSelector, List<String> nodeIds) {
        if (nodeIds.isEmpty()) {
            throw new IllegalArgumentException("grantNodes needs at least one node id in nodes");
        }
        this.shipSelector = shipSelector;
        this.nodeIds = List.copyOf(nodeIds);
    }

    @Override
    public String name() {
        return "grantNodes " + nodeIds + " to " + shipSelector;
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        FleetMemberAPI member = OpenSkillTreeStep.member(playerFleet, shipSelector);
        if (member == null) {
            return StepOutcome.failed("no fleet member matches \"" + shipSelector + "\"; use flagship, a fleet index, a hull id or a ship name");
        }
        ShipSkillData skillData = ShipSkillDataManager.get(member.getId());
        List<String> granted = new ArrayList<>();
        List<String> alreadyAllocated = new ArrayList<>();
        for (String nodeId : nodeIds) {
            SkillNode node = SkillTree.get(nodeId);
            if (node == null) {
                return StepOutcome.failed("no skill tree node has the id \"" + nodeId + "\"");
            }
            if (skillData.isAllocated(nodeId)) {
                alreadyAllocated.add(nodeId);
            } else {
                ShipTrees.allocateFleetGrant(skillData, node);
                granted.add(nodeId);
            }
        }
        ShipTreeSync.memberChanged(member, null);
        List<String> lost = new ArrayList<>();
        for (String nodeId : nodeIds) {
            if (!skillData.isAllocated(nodeId)) {
                lost.add(nodeId);
            }
        }
        String detail = member.getShipName() + " was granted " + granted + (alreadyAllocated.isEmpty() ? "" : " and already had " + alreadyAllocated);
        if (!lost.isEmpty()) {
            return StepOutcome.failed(detail + ", but the tree sync released " + lost);
        }
        return StepOutcome.passed(detail);
    }
}
