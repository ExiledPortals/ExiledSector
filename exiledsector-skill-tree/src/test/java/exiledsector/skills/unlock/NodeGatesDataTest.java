package exiledsector.skills.unlock;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.ProjectFiles;
import exiledsector.compat.NightcrossCompat;
import exiledsector.skills.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.tags.VolumeToggles;
import exiledsector.skills.tags.SkillTags;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NodeGatesDataTest {

    private static final String ABYSS_GATE = "gate_singularity_defeated";
    private static final String PASCAL_GATE = "gate_pascal_visited";
    private static final String EXISTENTIAL_THREAT_GATE = "gate_existential_threat_defeated";
    private static final String REMNANT_GATE = "gate_remnant_fought";
    private static final String OMEGA_GATE = "gate_omega_found";
    private static final String MOTHERSHIP_GATE = "gate_mothership_defeated";
    private static final String FROZEN_HEART_GATE = "gate_frozen_heart_visited";
    private static final String PROTOTYPE_GATE = "gate_ancient_prototype_found";
    private static final String EDITOR_VOCABULARY_FILE = "tools/editor_vocabulary.json";

    @BeforeAll
    static void loadRealData() throws Exception {
        RealSkillData.load();
        NodeGates.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeGates.DATA_PATH)));
    }

    @Test
    void everyGateTagInTheVocabularyHasConditionsAndNoConfiguredGateIsUnknown() throws Exception {
        JSONArray vocabularyGates = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(EDITOR_VOCABULARY_FILE)).getJSONObject("tags")
                .getJSONArray("gate");
        assertEquals(IntStream.range(0, vocabularyGates.length()).mapToObj(vocabularyGates::optString).collect(Collectors.toSet()),
                NodeGates.all().keySet());
        NodeGates.all().forEach((gateTag, conditions) -> assertTrue(!conditions.isEmpty(), gateTag));
    }

    @Test
    void eachWormholeGateHandsOutItsAnchorsByItsOwnRule() {
        assertEquals(NodeGates.AnchorRule.FREE, NodeGates.gate(PASCAL_GATE).anchorRule());
        for (String withheldGate : List.of(ABYSS_GATE, EXISTENTIAL_THREAT_GATE, FROZEN_HEART_GATE, REMNANT_GATE, OMEGA_GATE)) {
            assertEquals(NodeGates.AnchorRule.WITHHELD, NodeGates.gate(withheldGate).anchorRule(), withheldGate);
        }
        Set<String> rewardGates = NodeGates.all().keySet().stream().filter(gateTag -> NodeGates.gate(gateTag).rewardAnchor())
                .collect(Collectors.toSet());
        assertEquals(Set.of(ABYSS_GATE, EXISTENTIAL_THREAT_GATE), rewardGates);
    }

    @Test
    void theAbyssGateWaitsForTheSingularityToBeDefeated() {
        assertEquals(List.of(UnlockConditionType.RAT_SINGULARITY_DEFEATED),
                NodeGates.all().get(ABYSS_GATE).stream().map(UnlockCondition::getType).toList());
    }

    @Test
    void everyAbyssNodeAndTheWormholeIntoItAreGated() {
        List<String> ungated = SkillTree.getAllNodes().values().stream()
                .filter(node -> SkillTags.ABYSS_VOLUME.equals(node.getVolume()) || leadsIntoTheAbyss(node))
                .filter(node -> !node.getTags().contains(ABYSS_GATE))
                .map(SkillNode::getId).toList();

        assertTrue(ungated.isEmpty(), "Abyss nodes without the gate: " + ungated);
    }

    @Test
    void theNightcrossGatesWaitForAFoundAnchorTheExistentialThreatAndAnAncientPrototype() {
        List<UnlockCondition> pascalConditions = NodeGates.all().get(PASCAL_GATE);
        assertEquals(List.of(UnlockConditionType.ANCHOR_FOUND), pascalConditions.stream().map(UnlockCondition::getType).toList());
        assertEquals("nightcross", pascalConditions.get(0).getKey());
        assertEquals(List.of(UnlockConditionType.NIGHTCROSS_EXISTENTIAL_THREAT_DEFEATED),
                NodeGates.all().get(EXISTENTIAL_THREAT_GATE).stream().map(UnlockCondition::getType).toList());
        assertEquals(List.of(UnlockConditionType.NIGHTCROSS_ANCIENT_PROTOTYPE_FOUND),
                NodeGates.all().get(PROTOTYPE_GATE).stream().map(UnlockCondition::getType).toList());
    }

    @Test
    void everyNightcrossNodeAndTheWormholeIntoItWaitForPascal() {
        assertTrue(ungatedIn("nightcross", PASCAL_GATE).isEmpty(), "Nightcross nodes without the gate: " + ungatedIn("nightcross", PASCAL_GATE));
    }

    @Test
    void everyKestevenTaniaIxBattlegroupMelodicAndDustkeeperNodeWaitsForItsVolumesAnchorToBeFound() {
        for (String volume : List.of("kesteven", "tania", "ix_battlegroup", SkillTags.MELODIC_VOLUME, SkillTags.DUSTKEEPER_VOLUME)) {
            String gateTag = "gate_" + volume + "_anchor_found";
            List<UnlockCondition> conditions = NodeGates.all().get(gateTag);
            assertEquals(List.of(UnlockConditionType.ANCHOR_FOUND), conditions.stream().map(UnlockCondition::getType).toList(), gateTag);
            assertEquals(volume, conditions.get(0).getKey(), gateTag);
            assertEquals(NodeGates.AnchorRule.FREE, NodeGates.gate(gateTag).anchorRule(), gateTag);
            assertTrue(SkillTree.getAllNodes().values().stream().anyMatch(node -> volume.equals(node.getVolume())), volume);
            assertTrue(ungatedIn(volume, gateTag).isEmpty(), volume + " nodes without the gate: " + ungatedIn(volume, gateTag));
        }
    }

    @Test
    void everyEnigmaNodeAndTheWormholeIntoItWaitForTheFrozenHeartSystemToBeVisited() {
        assertEquals(List.of(UnlockConditionType.LOST_SECTOR_FROZEN_HEART_VISITED),
                NodeGates.all().get(FROZEN_HEART_GATE).stream().map(UnlockCondition::getType).toList());
        assertTrue(ungatedIn("enigma", FROZEN_HEART_GATE).isEmpty(), "Enigma nodes without the gate: " + ungatedIn("enigma", FROZEN_HEART_GATE));
    }

    @Test
    void everyRemnantNodeAndTheWormholeIntoItWaitUntilTheRemnantIsFought() {
        assertEquals(List.of(UnlockConditionType.REMNANT_FOUGHT),
                NodeGates.all().get(REMNANT_GATE).stream().map(UnlockCondition::getType).toList());
        assertTrue(ungatedIn(SkillTags.REDACTED_VOLUME, REMNANT_GATE).isEmpty(),
                "Remnant nodes without the gate: " + ungatedIn(SkillTags.REDACTED_VOLUME, REMNANT_GATE));
    }

    @Test
    void everyDomainDronesNodeAndTheWormholeIntoItWaitUntilAMothershipIsBeaten() {
        assertEquals(List.of(UnlockConditionType.MOTHERSHIP_DEFEATED),
                NodeGates.all().get(MOTHERSHIP_GATE).stream().map(UnlockCondition::getType).toList());
        assertEquals(NodeGates.AnchorRule.WITHHELD, NodeGates.gate(MOTHERSHIP_GATE).anchorRule());
        assertTrue(SkillTree.getAllNodes().values().stream().anyMatch(node -> SkillTags.DOMAIN_DRONES_VOLUME.equals(node.getVolume())));
        assertTrue(ungatedIn(SkillTags.DOMAIN_DRONES_VOLUME, MOTHERSHIP_GATE).isEmpty(),
                "Explorarium nodes without the gate: " + ungatedIn(SkillTags.DOMAIN_DRONES_VOLUME, MOTHERSHIP_GATE));
    }

    @Test
    void everyOmegaNodeAndTheWormholeIntoItWaitUntilOmegaIsFound() {
        assertEquals(List.of(UnlockConditionType.OMEGA_FOUND),
                NodeGates.all().get(OMEGA_GATE).stream().map(UnlockCondition::getType).toList());
        assertTrue(NodeGates.all().keySet().stream().allMatch(gateTag -> NodeGates.gate(gateTag).concealed() == gateTag.equals(OMEGA_GATE)),
                "Only the Omega gate keeps its area undrawn");
        assertTrue(ungatedIn(SkillTags.OMEGA_VOLUME, OMEGA_GATE).isEmpty(),
                "Omega nodes without the gate: " + ungatedIn(SkillTags.OMEGA_VOLUME, OMEGA_GATE));
    }

    @Test
    void everyStargazerNodeAndTheWormholeIntoItWaitForTheExistentialThreat() {
        assertTrue(ungatedIn("stargazer", EXISTENTIAL_THREAT_GATE).isEmpty(), "Stargazer nodes without the gate: " + ungatedIn("stargazer", EXISTENTIAL_THREAT_GATE));
    }

    @Test
    void everyStargazerNotableAndKeystoneCostsOneStardustCore() {
        List<SkillNode> paidNodes = SkillTree.getAllNodes().values().stream()
                .filter(node -> "stargazer".equals(node.getVolume()))
                .filter(node -> node.getType().getTier() == SkillTier.NOTABLE || node.getType().getTier() == SkillTier.KEYSTONE)
                .toList();
        assertEquals(5, paidNodes.size());
        paidNodes.forEach(node -> {
            assertEquals("na_stardust_core", node.getType().getItemCost().itemId(), node.getId());
            assertEquals(1f, node.getType().getItemCost().quantity(), node.getId());
        });
    }

    @Test
    void withoutNightcrossInstalledNoNightcrossOrStargazerNodeIsLocked() {
        assertEquals(List.of(), lockedNightcrossNodes(false));
    }

    @Test
    void withNightcrossInstalledAFreshSaveLocksEveryNightcrossAndStargazerNode() {
        List<String> volumeNodes = SkillTree.getAllNodes().values().stream()
                .filter(node -> VolumeToggles.NIGHTCROSS_VOLUMES.contains(node.getVolume())).map(SkillNode::getId).sorted().toList();
        assertEquals(volumeNodes, lockedNightcrossNodes(true));
    }

    private static List<String> lockedNightcrossNodes(boolean nightcrossInstalled) {
        try (TestGame game = TestGame.openInCampaign()) {
            when(game.sector().getStarSystem(anyString())).thenReturn(mock(StarSystemAPI.class));
            game.modManager();
            if (nightcrossInstalled) {
                game.enableMods(NightcrossCompat.MOD_ID);
            }
            return SkillTree.getAllNodes().values().stream()
                    .filter(node -> VolumeToggles.NIGHTCROSS_VOLUMES.contains(node.getVolume()))
                    .filter(node -> NodeGates.isLocked(node, null))
                    .map(SkillNode::getId).sorted().toList();
        }
    }

    @Test
    void eachTaniaMissionLocksItsOwnNavarchyNotable() {
        Map<String, UnlockConditionType> missionByNode = Map.of(
                "tania_carina_charge_1", UnlockConditionType.TANIA_BLOOD_TRAIL_DEFEATED,
                "tania_rise_from_the_ashes_1", UnlockConditionType.TANIA_FROST_FIRE_DEFEATED,
                "tania_fafnir_breeches_1", UnlockConditionType.TANIA_LAST_STRIVE_COMPLETED);
        missionByNode.forEach((nodeId, mission) -> {
            List<UnlockConditionType> gates = SkillTree.get(nodeId).getTags().stream().filter(NodeGates.all()::containsKey)
                    .flatMap(gateTag -> NodeGates.all().get(gateTag).stream()).map(UnlockCondition::getType).toList();
            assertEquals(Set.of(UnlockConditionType.ANCHOR_FOUND, mission), Set.copyOf(gates), nodeId);
            assertEquals(2, gates.size(), nodeId);
        });
    }

    private static List<String> ungatedIn(String volume, String gateTag) {
        return SkillTree.getAllNodes().values().stream()
                .filter(node -> volume.equals(node.getVolume()) || leadsInto(node, volume))
                .filter(node -> !node.getTags().contains(gateTag))
                .map(SkillNode::getId).toList();
    }

    private static boolean leadsInto(SkillNode node, String volume) {
        SkillNode paired = node.getPairedNodeId() == null ? null : SkillTree.get(node.getPairedNodeId());
        return paired != null && volume.equals(paired.getVolume());
    }

    @Test
    void everyAbyssNotableAndKeystoneCostsTwentyFiveAbyssalMatter() {
        SkillTree.getAllNodes().values().stream()
                .filter(node -> SkillTags.ABYSS_VOLUME.equals(node.getVolume()))
                .filter(node -> node.getType().getTier() == SkillTier.NOTABLE || node.getType().getTier() == SkillTier.KEYSTONE)
                .filter(node -> !node.getType().getId().equals("chronos_rhythms"))
                .forEach(node -> {
                    assertEquals("rat_abyssal_matter", node.getType().getItemCost().itemId(), node.getId());
                    assertEquals(25f, node.getType().getItemCost().quantity(), node.getId());
                });
    }

    @Test
    void chronosRhythmsCostsAChronosCore() {
        SkillItemCost itemCost = SkillTree.getAllNodes().get("chronos_rhythms_1").getType().getItemCost();
        assertEquals("rat_chronos_core", itemCost.itemId());
        assertEquals(1f, itemCost.quantity());
    }

    private static boolean leadsIntoTheAbyss(SkillNode node) {
        SkillNode paired = node.getPairedNodeId() == null ? null : SkillTree.get(node.getPairedNodeId());
        return paired != null && SkillTags.ABYSS_VOLUME.equals(paired.getVolume());
    }
}
