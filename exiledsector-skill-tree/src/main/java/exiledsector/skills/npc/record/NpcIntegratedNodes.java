package exiledsector.skills.npc.record;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ResearchStationNodes;
import exiledsector.skills.shiptree.ShipSkillData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class NpcIntegratedNodes {

    public static final int FROM_FITTED_S_MODS = -1;

    private NpcIntegratedNodes() {
    }

    public static int rolledAverageSMods(CampaignFleetAPI fleet) {
        if (fleet == null || !(fleet.getInflater() instanceof DefaultFleetInflater inflater)) {
            return FROM_FITTED_S_MODS;
        }
        return inflater.getAverageNumSMods();
    }

    public static int count(FleetMemberAPI member, int rolledAverageSMods, Random random) {
        int fittedSMods = member.getVariant().getSMods().size();
        if (rolledAverageSMods <= 0 || member.isCivilian()) {
            return fittedSMods;
        }
        return Math.max(fittedSMods, DefaultFleetInflater.getMaxSMods(member.getVariant(), rolledAverageSMods, random));
    }

    public static void mark(ShipSkillData shipData, int count, List<String> priorityNodeIds, Random random) {
        if (shipData == null || count <= 0) {
            return;
        }
        List<String> integrableNodeIds = integrableNodeIds(shipData);
        List<String> candidateNodeIds = new ArrayList<>();
        for (String nodeId : priorityNodeIds) {
            if (integrableNodeIds.contains(nodeId) && !candidateNodeIds.contains(nodeId)) {
                candidateNodeIds.add(nodeId);
            }
        }
        List<String> otherNodeIds = new ArrayList<>(integrableNodeIds);
        otherNodeIds.removeAll(candidateNodeIds);
        Collections.shuffle(otherNodeIds, random);
        candidateNodeIds.addAll(otherNodeIds);
        candidateNodeIds.subList(0, Math.min(count, candidateNodeIds.size())).forEach(shipData::integrate);
    }

    public static int ofTypes(ShipSkillData shipData, List<String> typeIds) {
        if (shipData == null || typeIds.isEmpty()) {
            return 0;
        }
        int nodes = 0;
        for (AllocatedNode allocated : AllocatedNode.of(shipData)) {
            if (allocated.effectiveType() != null && typeIds.contains(allocated.effectiveType().getId())) {
                nodes++;
            }
        }
        return nodes;
    }

    static void restore(ShipSkillData shipData, List<String> savedNodeIds) {
        List<String> integrableNodeIds = integrableNodeIds(shipData);
        for (String nodeId : savedNodeIds) {
            if (integrableNodeIds.contains(nodeId)) {
                shipData.integrate(nodeId);
            }
        }
    }

    static List<String> integrableNodeIds(ShipSkillData shipData) {
        List<String> nodeIds = new ArrayList<>();
        for (AllocatedNode allocated : AllocatedNode.of(shipData)) {
            if (allocated.effectiveType() != null && allocated.effectiveType().isIntegrable() && !shipData.isFleetGranted(allocated.node().getId())
                    && !ResearchStationNodes.isStationNode(allocated.node())) {
                nodeIds.add(allocated.node().getId());
            }
        }
        return nodeIds;
    }
}
