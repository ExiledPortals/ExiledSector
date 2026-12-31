package exiledsector.skills.npc.plan;

import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

final class NpcTreeCache<T> {

    private final Map<String, T> valuesByKey = new ConcurrentHashMap<>();
    private SkillTreeTopology cachedTopology;

    T valueOf(String key, Supplier<T> value) {
        SkillTreeTopology topology = SkillTree.topology();
        if (topology != cachedTopology) {
            valuesByKey.clear();
            cachedTopology = topology;
        }
        return valuesByKey.computeIfAbsent(key, unused -> value.get());
    }
}
