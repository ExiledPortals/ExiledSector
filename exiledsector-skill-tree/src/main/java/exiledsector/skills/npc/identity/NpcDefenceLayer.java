package exiledsector.skills.npc.identity;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

public enum NpcDefenceLayer {
    SHIELD(Set.of("shield", "front_shield", "omni_shield")),
    ARMOUR(Set.of("armour", "shieldless")),
    PHASE(Set.of("phase"));

    private final Set<String> tags;

    NpcDefenceLayer(Set<String> tags) {
        this.tags = tags;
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
