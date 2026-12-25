package exiledsector.data;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.compat.NightcrossCompat;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.VolumeToggle;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionType;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NodeGateDataTest {

    private static final String ABYSS_GATE = "gate_singularity_defeated";
    private static final String PASCAL_GATE = "gate_pascal_visited";
    private static final String EXISTENTIAL_THREAT_GATE = "gate_existential_threat_defeated";
    private static final String PROTOTYPE_GATE = "gate_ancient_prototype_found";
    private static final String FROZEN_HEART_GATE = "gate_frozen_heart_visited";
    private static final String REMNANT_GATE = "gate_remnant_fought";
    private static final String MOTHERSHIP_GATE = "gate_mothership_defeated";
    private static final String OMEGA_GATE = "gate_omega_found";
    private static final List<String> ANCHOR_FOUND_VOLUMES = List.of("kesteven", "tania", "ix_battlegroup", SkillTags.MELODIC_VOLUME,
            SkillTags.DUSTKEEPER_VOLUME);
    private static final String EDITOR_VOCABULARY_FILE = "tools/editor_vocabulary.json";
    private static final String CHRONOS_RHYTHMS_TYPE = "chronos_rhythms";

    private record GateCondition(UnlockConditionType type, String key) {
    }

    @BeforeEach
    void loadTreeAndGates() throws Exception {
        RealSkillData.load();
        NodeGates.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeGates.DATA_PATH)));
    }

    private static String anchorFoundGate(String volume) {
        return "gate_" + volume + "_anchor_found";
    }

    private static Map<String, GateCondition> designedConditions() {
        Map<String, GateCondition> conditions = new LinkedHashMap<>(Map.ofEntries(
                entry(ABYSS_GATE, new GateCondition(UnlockConditionType.RAT_SINGULARITY_DEFEATED, null)),
                entry(PASCAL_GATE, new GateCondition(UnlockConditionType.ANCHOR_FOUND, "nightcross")),
                entry(EXISTENTIAL_THREAT_GATE, new GateCondition(UnlockConditionType.NIGHTCROSS_EXISTENTIAL_THREAT_DEFEATED, null)),
                entry(PROTOTYPE_GATE, new GateCondition(UnlockConditionType.NIGHTCROSS_ANCIENT_PROTOTYPE_FOUND, null)),
                entry(FROZEN_HEART_GATE, new GateCondition(UnlockConditionType.LOST_SECTOR_FROZEN_HEART_VISITED, null)),
                entry(REMNANT_GATE, new GateCondition(UnlockConditionType.REMNANT_FOUGHT, null)),
                entry(MOTHERSHIP_GATE, new GateCondition(UnlockConditionType.MOTHERSHIP_DEFEATED, null)),
                entry(OMEGA_GATE, new GateCondition(UnlockConditionType.OMEGA_FOUND, null))));
        ANCHOR_FOUND_VOLUMES.forEach(volume -> conditions.put(anchorFoundGate(volume), new GateCondition(UnlockConditionType.ANCHOR_FOUND, volume)));
        return conditions;
    }

    private static Map<String, String> gateByVolume() {
        Map<String, String> gates = new LinkedHashMap<>(Map.of(
                SkillTags.ABYSS_VOLUME, ABYSS_GATE,
                "nightcross", PASCAL_GATE,
                "stargazer", EXISTENTIAL_THREAT_GATE,
                "enigma", FROZEN_HEART_GATE,
                SkillTags.REDACTED_VOLUME, REMNANT_GATE,
                SkillTags.DOMAIN_DRONES_VOLUME, MOTHERSHIP_GATE,
                SkillTags.OMEGA_VOLUME, OMEGA_GATE));
        ANCHOR_FOUND_VOLUMES.forEach(volume -> gates.put(volume, anchorFoundGate(volume)));
        return gates;
    }

    private static List<SkillNode> nodes() {
        return SkillTree.topology().sortedById();
    }

    private static boolean inOrLeadsInto(SkillNode node, Predicate<String> volumes) {
        SkillNode paired = node.getPairedNodeId() == null ? null : SkillTree.get(node.getPairedNodeId());
        return volumes.test(node.getVolume()) || paired != null && volumes.test(paired.getVolume());
    }

    @Test
    void theEditorsGateTagsAreExactlyTheConfiguredGatesAndEachHasConditions() throws Exception {
        JSONArray vocabularyGates = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(EDITOR_VOCABULARY_FILE)).getJSONObject("tags")
                .getJSONArray("gate");
        Set<String> editorGates = IntStream.range(0, vocabularyGates.length()).mapToObj(vocabularyGates::optString).collect(Collectors.toSet());
        List<String> violations = new ArrayList<>();
        editorGates.stream().filter(gate -> !NodeGates.all().containsKey(gate)).sorted().forEach(gate -> violations.add(gate + " has no conditions"));
        NodeGates.all().forEach((gate, conditions) -> {
            if (!editorGates.contains(gate)) {
                violations.add(gate + " is not in " + EDITOR_VOCABULARY_FILE);
            }
            if (conditions.isEmpty()) {
                violations.add(gate + " has no conditions");
            }
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void everyGateWaitsForItsOwnCondition() {
        List<String> violations = new ArrayList<>();
        designedConditions().forEach((gate, designed) -> {
            List<UnlockCondition> conditions = NodeGates.all().getOrDefault(gate, List.of());
            List<UnlockConditionType> types = conditions.stream().map(UnlockCondition::getType).toList();
            if (!types.equals(List.of(designed.type()))) {
                violations.add(gate + " waits for " + types + " instead of " + designed.type());
            } else if (designed.key() != null && !designed.key().equals(conditions.get(0).getKey())) {
                violations.add(gate + " waits for " + conditions.get(0).getKey() + " instead of " + designed.key());
            }
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void everyGateHandsOutAnchorsAndKeepsItsAreaDrawnByItsOwnRule() {
        Map<String, NodeGates.AnchorRule> designedRules = new LinkedHashMap<>(Map.of(
                PASCAL_GATE, NodeGates.AnchorRule.FREE,
                ABYSS_GATE, NodeGates.AnchorRule.WITHHELD,
                EXISTENTIAL_THREAT_GATE, NodeGates.AnchorRule.WITHHELD,
                FROZEN_HEART_GATE, NodeGates.AnchorRule.WITHHELD,
                REMNANT_GATE, NodeGates.AnchorRule.WITHHELD,
                OMEGA_GATE, NodeGates.AnchorRule.WITHHELD,
                MOTHERSHIP_GATE, NodeGates.AnchorRule.WITHHELD));
        ANCHOR_FOUND_VOLUMES.forEach(volume -> designedRules.put(anchorFoundGate(volume), NodeGates.AnchorRule.FREE));
        List<String> violations = new ArrayList<>();
        designedRules.forEach((gate, rule) -> {
            if (NodeGates.gate(gate).anchorRule() != rule) {
                violations.add(gate + " hands out anchors " + NodeGates.gate(gate).anchorRule() + " instead of " + rule);
            }
        });
        Set<String> rewardGates = new TreeSet<>();
        NodeGates.all().keySet().stream().filter(gate -> NodeGates.gate(gate).rewardAnchor()).forEach(rewardGates::add);
        if (!rewardGates.equals(new TreeSet<>(Set.of(ABYSS_GATE, EXISTENTIAL_THREAT_GATE)))) {
            violations.add("reward anchor gates are " + rewardGates);
        }
        NodeGates.all().keySet().stream().filter(gate -> NodeGates.gate(gate).concealed() != gate.equals(OMEGA_GATE))
                .forEach(gate -> violations.add(gate + " is concealed " + NodeGates.gate(gate).concealed() + "; only the Omega gate keeps its area undrawn"));
        assertEquals(List.of(), violations);
    }

    @Test
    void everyNodeInAGatedVolumeAndTheWormholeIntoItCarryThatVolumesGate() {
        List<String> violations = new ArrayList<>();
        gateByVolume().forEach((volume, gate) -> {
            if (nodes().stream().noneMatch(node -> volume.equals(node.getVolume()))) {
                violations.add(volume + " has no nodes");
            }
            nodes().stream().filter(node -> inOrLeadsInto(node, volume::equals)).filter(node -> !node.getTags().contains(gate))
                    .forEach(node -> violations.add(node.getId() + " lacks " + gate));
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void eachTaniaMissionLocksItsOwnNavarchyNotable() {
        Map<String, UnlockConditionType> missionByNode = Map.of(
                "tania_carina_charge_1", UnlockConditionType.TANIA_BLOOD_TRAIL_DEFEATED,
                "tania_rise_from_the_ashes_1", UnlockConditionType.TANIA_FROST_FIRE_DEFEATED,
                "tania_fafnir_breeches_1", UnlockConditionType.TANIA_LAST_STRIVE_COMPLETED);
        List<String> violations = new ArrayList<>();
        new TreeMap<>(missionByNode).forEach((nodeId, mission) -> {
            List<UnlockConditionType> gates = SkillTree.get(nodeId).getTags().stream().filter(NodeGates.all()::containsKey)
                    .flatMap(gate -> NodeGates.all().get(gate).stream()).map(UnlockCondition::getType).toList();
            if (gates.size() != 2 || !Set.copyOf(gates).equals(Set.of(UnlockConditionType.ANCHOR_FOUND, mission))) {
                violations.add(nodeId + " waits for " + gates + " instead of the anchor and " + mission);
            }
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void nightcrossAndStargazerNodesAreLockedOnAFreshSaveOnlyWhenNightcrossIsInstalled() {
        List<String> volumeNodes = nodes().stream().filter(node -> VolumeToggle.NIGHTCROSS.volumes().contains(node.getVolume()))
                .map(SkillNode::getId).sorted().toList();
        List<String> violations = new ArrayList<>();
        lockedNightcrossNodes(false).forEach(nodeId -> violations.add(nodeId + " is locked without Nightcross"));
        List<String> lockedWithNightcross = lockedNightcrossNodes(true);
        volumeNodes.stream().filter(nodeId -> !lockedWithNightcross.contains(nodeId))
                .forEach(nodeId -> violations.add(nodeId + " is open on a fresh save with Nightcross"));
        assertEquals(List.of(), violations);
    }

    private static List<String> lockedNightcrossNodes(boolean nightcrossInstalled) {
        try (TestGame game = TestGame.openInCampaign()) {
            when(game.sector().getStarSystem(anyString())).thenReturn(mock(StarSystemAPI.class));
            game.modManager();
            if (nightcrossInstalled) {
                game.enableMods(NightcrossCompat.MOD_ID);
            }
            return nodes().stream()
                    .filter(node -> VolumeToggle.NIGHTCROSS.volumes().contains(node.getVolume()))
                    .filter(node -> NodeGates.isLocked(node, null))
                    .map(SkillNode::getId).sorted().toList();
        }
    }

    @Test
    void everyStargazerAndAbyssNotableAndKeystoneCostsItsVolumesItem() {
        Map<String, String> itemByVolume = Map.of("stargazer", "na_stardust_core", SkillTags.ABYSS_VOLUME, "rat_abyssal_matter");
        List<String> violations = new ArrayList<>();
        new TreeMap<>(itemByVolume).forEach((volume, volumeItem) -> {
            List<SkillNode> paidNodes = nodes().stream().filter(node -> volume.equals(node.getVolume()))
                    .filter(node -> node.getType().getTier() == SkillTier.NOTABLE || node.getType().getTier() == SkillTier.KEYSTONE).toList();
            if (paidNodes.isEmpty()) {
                violations.add(volume + " has no notable or keystone");
            }
            for (SkillNode node : paidNodes) {
                String expectedItem = CHRONOS_RHYTHMS_TYPE.equals(node.getType().getId()) ? "rat_chronos_core" : volumeItem;
                SkillItemCost itemCost = node.getType().getItemCost();
                if (itemCost == null || !expectedItem.equals(itemCost.itemId())) {
                    violations.add(node.getId() + " costs " + (itemCost == null ? "nothing" : itemCost.itemId()) + " instead of " + expectedItem);
                }
            }
        });
        assertEquals(List.of(), violations);
    }

    private static List<SkillNode> loadWithoutRat(TestGame game) throws Exception {
        when(game.settings().getCommoditySpec(anyString())).thenAnswer(invocation ->
                ((String) invocation.getArgument(0)).startsWith("rat_") ? null : mock(CommoditySpecAPI.class));
        game.memory().set("$playerCanUseGates", true);
        RealSkillData.load();
        NodeGates.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeGates.DATA_PATH)));
        return nodes().stream().filter(node -> inOrLeadsInto(node, VolumeToggle.RANDOM_ASSORTMENT.volumes()::contains)).toList();
    }

    @Test
    void withoutRatNoRatVolumeNodeIsLockedOrCostsAnItem() throws Exception {
        List<String> violations = new ArrayList<>();
        try (TestGame game = TestGame.openInCampaign()) {
            List<SkillNode> ratVolumeNodes = loadWithoutRat(game);
            if (ratVolumeNodes.isEmpty()) {
                violations.add("no node is in a RAT volume");
            }
            for (SkillNode node : ratVolumeNodes) {
                if (SkillTypeUnlockStatus.isLocked(node.getType(), null) || NodeGates.isLocked(node, null)) {
                    violations.add(node.getId() + " is locked without RAT");
                }
                if (node.getType().getItemCost() != null) {
                    violations.add(node.getId() + " costs " + node.getType().getItemCost().itemId() + ", which doesn't exist without RAT");
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void withoutRatNoRatVolumeTooltipShowsARawRatId() throws Exception {
        List<String> violations = new ArrayList<>();
        try (TestGame game = TestGame.openInCampaign()) {
            for (SkillNode node : loadWithoutRat(game)) {
                for (HullSize hullSize : new HullSize[]{null, HullSize.FRIGATE, HullSize.CAPITAL_SHIP}) {
                    for (DescriptionLine line : SkillNode.describeMechanics(node.getType(), hullSize).all()) {
                        if (line.text().plain().contains("rat_")) {
                            violations.add(node.getId() + " (" + hullSize + "): " + line.text().plain());
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), violations);
    }
}
