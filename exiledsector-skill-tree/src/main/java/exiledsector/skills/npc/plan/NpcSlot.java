package exiledsector.skills.npc.plan;

import java.util.List;
import java.util.Map;

public record NpcSlot(String id, List<NpcShipBuild> shipBuilds, Map<String, Float> treeFocus, Map<String, Float> officerSkills,
                      List<NpcWeightedBuildaround> buildarounds, boolean prefersSpeed) {

    public NpcSlot {
        shipBuilds = List.copyOf(shipBuilds);
        treeFocus = Map.copyOf(treeFocus);
        officerSkills = Map.copyOf(officerSkills);
        buildarounds = List.copyOf(buildarounds);
    }

    public NpcPlanSlot withShare(NpcPlanShare share) {
        return new NpcPlanSlot(id, share, shipBuilds, treeFocus, officerSkills, buildarounds, prefersSpeed);
    }
}
