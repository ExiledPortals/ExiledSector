package exiledsector.skills.npc.build;

import java.util.List;

public record NpcBuildaroundNeeds(List<String> requiredTypeIds, List<String> integratedTypeIds, String affinityTag) {

    public static final NpcBuildaroundNeeds NONE = new NpcBuildaroundNeeds(List.of(), List.of(), null);

    public NpcBuildaroundNeeds {
        requiredTypeIds = requiredTypeIds == null ? List.of() : List.copyOf(requiredTypeIds);
        integratedTypeIds = integratedTypeIds == null ? List.of() : List.copyOf(integratedTypeIds);
    }
}
