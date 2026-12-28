package exiledsector.skills.npc.build;

import exiledsector.skills.npc.identity.NpcDefenceLayer;

import java.util.List;
import java.util.Map;

public record NpcBuildaroundNeeds(List<String> requiredTypeIds, List<String> integratedTypeIds, String affinityTag,
                                  Map<String, List<String>> alternativeTypeIdsByTypeId, List<String> optionalTypeIds,
                                  NpcDefenceLayer followedLayer) {

    public static final NpcBuildaroundNeeds NONE = new NpcBuildaroundNeeds(List.of(), List.of(), null);

    public NpcBuildaroundNeeds {
        requiredTypeIds = requiredTypeIds == null ? List.of() : List.copyOf(requiredTypeIds);
        integratedTypeIds = integratedTypeIds == null ? List.of() : List.copyOf(integratedTypeIds);
        alternativeTypeIdsByTypeId = alternativeTypeIdsByTypeId == null ? Map.of() : Map.copyOf(alternativeTypeIdsByTypeId);
        optionalTypeIds = optionalTypeIds == null ? List.of() : List.copyOf(optionalTypeIds);
    }

    public NpcBuildaroundNeeds(List<String> requiredTypeIds, List<String> integratedTypeIds, String affinityTag,
                               Map<String, List<String>> alternativeTypeIdsByTypeId, List<String> optionalTypeIds) {
        this(requiredTypeIds, integratedTypeIds, affinityTag, alternativeTypeIdsByTypeId, optionalTypeIds, null);
    }

    public NpcBuildaroundNeeds(List<String> requiredTypeIds, List<String> integratedTypeIds, String affinityTag,
                               Map<String, List<String>> alternativeTypeIdsByTypeId) {
        this(requiredTypeIds, integratedTypeIds, affinityTag, alternativeTypeIdsByTypeId, List.of());
    }

    public NpcBuildaroundNeeds(List<String> requiredTypeIds, List<String> integratedTypeIds, String affinityTag) {
        this(requiredTypeIds, integratedTypeIds, affinityTag, Map.of());
    }

    public List<String> alternativesTo(String typeId) {
        return alternativeTypeIdsByTypeId.getOrDefault(typeId, List.of());
    }
}
