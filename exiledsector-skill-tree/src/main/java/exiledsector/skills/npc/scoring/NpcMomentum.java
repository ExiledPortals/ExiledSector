package exiledsector.skills.npc.scoring;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class NpcMomentum {

    static final float LINK_STEP = 0.25f;
    static final float MAX_MULTIPLIER = 3f;
    static final float MIN_TYPE_MULTIPLIER = 0.1f;
    static final float UNTOUCHED_AFTER_HALFWAY = 0.5f;
    static final int RARE_KEY_NODE_COUNT = 10;
    static final float OPPOSED_MULTIPLIER = 0.1f;
    private static final float UNTOUCHED = 1f;
    private static final Set<String> UNLINKED_TAGS = Set.of("campaign_only", "player_only", "station_subsystem");
    private static final Map<String, String> THEME_BY_REQUIREMENT = Map.of(
            "req_shields", "shield", "req_phase", "phase", "req_strikecraft_bays", "strikecraft", "req_ballistic", "ballistic",
            "req_missile", "missile", "req_energy", "energy", "req_beam", "beam", "req_offensive_beam", "beam",
            "req_non_beam_energy", "non_beam_energy");

    private static SkillTreeTopology countedTopology;
    private static Map<String, Integer> countedNodesByKey;

    private final Map<String, Integer> nodeCountByKey;
    private final Map<String, Set<String>> linkKeysByTypeId = new HashMap<>();
    private final Map<String, Float> multiplierByKey = new HashMap<>();
    private final Map<String, Float> multiplierByTypeId = new HashMap<>();
    private final Set<String> opposedTags = new HashSet<>();
    private final Set<String> goalTags = new HashSet<>();
    private boolean pastHalfway;

    private NpcMomentum(Map<String, Integer> nodeCountByKey) {
        this.nodeCountByKey = nodeCountByKey;
    }

    public static NpcMomentum over(SkillTreeTopology topology) {
        if (topology != countedTopology) {
            countedNodesByKey = nodeCountsByKey(topology);
            countedTopology = topology;
        }
        return new NpcMomentum(countedNodesByKey);
    }

    private static Map<String, Integer> nodeCountsByKey(SkillTreeTopology topology) {
        Map<String, Integer> nodeCountByKey = new HashMap<>();
        for (SkillNode node : topology.sortedById()) {
            Set<String> nodeKeys = new LinkedHashSet<>(linkKeys(node.getType()));
            for (String optionId : node.getType().getChoiceOptionIds()) {
                nodeKeys.addAll(linkKeys(SkillTree.getType(optionId)));
            }
            nodeKeys.forEach(key -> nodeCountByKey.merge(key, 1, Integer::sum));
        }
        return Collections.unmodifiableMap(nodeCountByKey);
    }

    public static Set<String> linkKeys(SkillType type) {
        Set<String> keys = new LinkedHashSet<>();
        if (type == null) {
            return keys;
        }
        for (String tag : type.getTags()) {
            if (UNLINKED_TAGS.contains(tag)) {
                continue;
            }
            if (tag.startsWith("req_")) {
                String theme = THEME_BY_REQUIREMENT.get(tag);
                if (theme != null) {
                    keys.add(theme);
                }
                continue;
            }
            keys.add(tag);
        }
        keys.addAll(NpcNodeTags.positiveTags(type));
        keys.addAll(NpcNodeTags.layersOf(type));
        return keys;
    }

    public static boolean doesNothingInBattle(SkillType type) {
        if (type == null) {
            return false;
        }
        for (String tag : type.getTags()) {
            if (UNLINKED_TAGS.contains(tag)) {
                return true;
            }
        }
        return false;
    }

    private Set<String> cachedLinkKeys(SkillType type) {
        return linkKeysByTypeId.computeIfAbsent(type.getId(), typeId -> linkKeys(type));
    }

    public void record(SkillType allocatedType) {
        if (allocatedType == null) {
            return;
        }
        for (String key : cachedLinkKeys(allocatedType)) {
            float raised = multiplierByKey.getOrDefault(key, UNTOUCHED) * (1f + LINK_STEP * rarity(key));
            multiplierByKey.put(key, Math.min(MAX_MULTIPLIER, raised));
        }
        opposedTags.addAll(NpcNodeTags.opposingTags(allocatedType));
        if (NpcGoalTier.isGoal(allocatedType.getTier())) {
            goalTags.addAll(NpcNodeTags.positiveTags(allocatedType));
        }
        NpcSynergies.fedBy(allocatedType.getId()).forEach((targetTypeId, weight) -> {
            float changed = multiplierByTypeId.getOrDefault(targetTypeId, UNTOUCHED) * weight;
            multiplierByTypeId.put(targetTypeId, Math.max(MIN_TYPE_MULTIPLIER, Math.min(MAX_MULTIPLIER, changed)));
        });
    }

    public void passHalfway() {
        pastHalfway = true;
    }

    public boolean isPastHalfway() {
        return pastHalfway;
    }

    public float multiplier(SkillType candidateType) {
        float untouched = pastHalfway ? UNTOUCHED_AFTER_HALFWAY : UNTOUCHED;
        float strongest = untouched;
        for (String key : cachedLinkKeys(candidateType)) {
            strongest = Math.max(strongest, multiplierByKey.getOrDefault(key, untouched));
        }
        float opposed = Collections.disjoint(NpcNodeTags.positiveTags(candidateType), opposedTags) ? UNTOUCHED : OPPOSED_MULTIPLIER;
        return strongest * multiplierByTypeId.getOrDefault(candidateType.getId(), UNTOUCHED) * opposed;
    }

    public boolean conflicts(SkillType candidateType) {
        return !Collections.disjoint(NpcNodeTags.positiveTags(candidateType), opposedTags)
                || !Collections.disjoint(NpcNodeTags.opposingTags(candidateType), goalTags);
    }

    public float strongestKeyMultiplier(Collection<String> keys) {
        float strongest = UNTOUCHED;
        for (String key : keys) {
            strongest = Math.max(strongest, multiplierByKey.getOrDefault(key, UNTOUCHED));
        }
        return strongest;
    }

    public boolean linksTo(SkillType candidateType, float threshold) {
        for (String key : cachedLinkKeys(candidateType)) {
            if (multiplierByKey.getOrDefault(key, UNTOUCHED) >= threshold) {
                return true;
            }
        }
        return multiplierByTypeId.getOrDefault(candidateType.getId(), UNTOUCHED) >= threshold;
    }

    public boolean sharesKey(SkillType candidateType, Collection<String> keys) {
        for (String key : cachedLinkKeys(candidateType)) {
            if (keys.contains(key)) {
                return true;
            }
        }
        return false;
    }

    float rarity(String key) {
        int nodeCount = nodeCountByKey.getOrDefault(key, 1);
        return Math.min(1f, RARE_KEY_NODE_COUNT / (float) Math.max(1, nodeCount));
    }
}
