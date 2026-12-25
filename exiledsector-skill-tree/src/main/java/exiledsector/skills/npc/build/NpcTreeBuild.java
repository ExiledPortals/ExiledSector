package exiledsector.skills.npc.build;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.npc.identity.NpcBuildIdentity;

import java.util.List;

public record NpcTreeBuild(ShipSkillData shipData, List<NpcBuildStep> steps, String roleId, List<String> integrationPriority,
                           NpcBuildIdentity identity) {

    public NpcTreeBuild {
        steps = List.copyOf(steps);
        integrationPriority = integrationPriority == null ? List.of() : List.copyOf(integrationPriority);
    }

    public NpcTreeBuild(ShipSkillData shipData, List<NpcBuildStep> steps) {
        this(shipData, steps, null, List.of(), null);
    }
}
