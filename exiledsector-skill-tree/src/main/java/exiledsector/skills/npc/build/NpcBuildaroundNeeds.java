package exiledsector.skills.npc.build;

import java.util.List;
import java.util.Map;

public record NpcBuildaroundNeeds(List<String> requiredTypeIds, List<String> integratedTypeIds, String affinityTag,
                                  Map<String, List<String>> alternativeTypeIdsByTypeId) {

    public static final NpcBuildaroundNeeds NONE = new NpcBuildaroundNeeds(List.of(), List.of(), null);

    public NpcBuildaroundNeeds {
        requiredTypeIds = requiredTypeIds == null ? List.of() : List.copyOf(requiredTypeIds);
        integratedTypeIds = integratedTypeIds == null ? List.of() : List.copyOf(integratedTypeIds);
        alternativeTypeIdsByTypeId = alternativeTypeIdsByTypeId == null ? Map.of() : Map.copyOf(alternativeTypeIdsByTypeId);
    }

    public NpcBuildaroundNeeds(List<String> requiredTypeIds, List<String> integratedTypeIds, String affinityTag) {
        this(requiredTypeIds, integratedTypeIds, affinityTag, Map.of());
    }

    public List<String> alternativesTo(String typeId) {
        return alternativeTypeIdsByTypeId.getOrDefault(typeId, List.of());
    }
}
