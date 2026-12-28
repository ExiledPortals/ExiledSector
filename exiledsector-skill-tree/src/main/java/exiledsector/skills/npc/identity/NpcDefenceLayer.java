package exiledsector.skills.npc.identity;

import exiledsector.data.EnumKeys;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

public enum NpcDefenceLayer {
    SHIELD(Set.of("shield", "front_shield", "omni_shield")),
    ARMOUR(Set.of("armour", "shieldless")),
    PHASE(Set.of("phase"));

    private static final String HULL_CONDITION_SUFFIX = "_hull";

    private final Set<String> tags;
    NpcDefenceLayer(Set<String> tags) {
        this.tags = tags;
    }

    public String hullConditionId() {
        return EnumKeys.key(this) + HULL_CONDITION_SUFFIX;
    }

    public static NpcDefenceLayer byHullConditionId(String conditionId) {
        return EnumKeys.byId(values(), NpcDefenceLayer::hullConditionId, conditionId);
    }

    public static Set<NpcDefenceLayer> servedBy(Collection<String> nodeKeys) {
        Set<NpcDefenceLayer> layers = EnumSet.noneOf(NpcDefenceLayer.class);
        for (NpcDefenceLayer layer : values()) {
            for (String tag : layer.tags) {
                if (nodeKeys.contains(tag)) {
                    layers.add(layer);
                }
            }
        }
        return layers;
    }
}
