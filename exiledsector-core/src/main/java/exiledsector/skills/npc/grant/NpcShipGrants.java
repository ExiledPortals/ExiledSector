package exiledsector.skills.npc.grant;

import exiledsector.skills.skilleffect.SkillEffect;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcShipGrants(List<String> nodeIds, Map<SkillEffect, Float> effects, List<String> auraHullItemIds, boolean elite) {

    public static final NpcShipGrants NONE = new NpcShipGrants(List.of(), Map.of(), List.of(), false);

    public NpcShipGrants {
        nodeIds = List.copyOf(nodeIds);
        effects = Collections.unmodifiableMap(new LinkedHashMap<>(effects));
        auraHullItemIds = List.copyOf(auraHullItemIds);
    }

    public boolean isEmpty() {
        return nodeIds.isEmpty() && effects.isEmpty() && auraHullItemIds.isEmpty() && !elite;
    }

    static final class Builder {

        private final Set<String> nodeIds = new LinkedHashSet<>();
        private final Map<SkillEffect, Float> effects = new LinkedHashMap<>();
        private final Set<String> auraHullItemIds = new LinkedHashSet<>();
        private boolean elite;

        Builder node(String nodeId) {
            nodeIds.add(nodeId);
            return this;
        }

        Builder effect(SkillEffect effect, float magnitude) {
            effects.merge(effect, magnitude, Float::sum);
            return this;
        }

        Builder aura(String hullItemId) {
            auraHullItemIds.add(hullItemId);
            return this;
        }

        Builder elite() {
            elite = true;
            return this;
        }

        NpcShipGrants build() {
            NpcShipGrants built = new NpcShipGrants(List.copyOf(nodeIds), effects, List.copyOf(auraHullItemIds), elite);
            return built.isEmpty() ? NONE : built;
        }
    }
}
