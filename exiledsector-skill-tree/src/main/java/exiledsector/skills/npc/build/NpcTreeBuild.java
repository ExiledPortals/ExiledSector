package exiledsector.skills.npc.build;

import exiledsector.skills.ShipSkillData;

import java.util.List;

public record NpcTreeBuild(ShipSkillData shipData, List<NpcBuildStep> steps, String roleId, List<String> integrationPriority) {

    public NpcTreeBuild {
        steps = List.copyOf(steps);
        integrationPriority = integrationPriority == null ? List.of() : List.copyOf(integrationPriority);
    }

    public NpcTreeBuild(ShipSkillData shipData, List<NpcBuildStep> steps) {
        this(shipData, steps, null, List.of());
    }
}
