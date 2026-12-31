package exiledsector.skills.npc.build;

import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.identity.NpcDefenceLayer;

import java.util.List;
import java.util.Map;

public record NpcBuildaroundNeeds(List<String> requiredTypeIds, List<String> integratedTypeIds, NpcTechLevel affinity,
                                  Map<String, List<String>> alternativeTypeIdsByTypeId, List<String> optionalTypeIds,
                                  NpcDefenceLayer followedLayer) {

    public static final NpcBuildaroundNeeds NONE = requiring(List.of());

    public NpcBuildaroundNeeds {
        requiredTypeIds = List.copyOf(requiredTypeIds);
        integratedTypeIds = List.copyOf(integratedTypeIds);
        alternativeTypeIdsByTypeId = Map.copyOf(alternativeTypeIdsByTypeId);
        optionalTypeIds = List.copyOf(optionalTypeIds);
    }

    public static NpcBuildaroundNeeds requiring(List<String> requiredTypeIds) {
        return new NpcBuildaroundNeeds(requiredTypeIds, List.of(), null, Map.of(), List.of(), null);
    }

    public List<String> alternativesTo(String typeId) {
        return alternativeTypeIdsByTypeId.getOrDefault(typeId, List.of());
    }
}
