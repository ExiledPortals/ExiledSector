package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.unlock.NodeGates;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NodeGateDataTest {

    private static final String ABYSS_GATE = "gate_singularity_defeated";
    private static final String PASCAL_GATE = "gate_pascal_visited";
    private static final String EXISTENTIAL_THREAT_GATE = "gate_existential_threat_defeated";
    private static final String FROZEN_HEART_GATE = "gate_frozen_heart_visited";
    private static final String REMNANT_GATE = "gate_remnant_fought";
    private static final String MOTHERSHIP_GATE = "gate_mothership_defeated";
    private static final String OMEGA_GATE = "gate_omega_found";
    private static final List<String> ANCHOR_FOUND_VOLUMES = List.of("kesteven", "tania", "ix_battlegroup", SkillTags.MELODIC_VOLUME,
            SkillTags.DUSTKEEPER_VOLUME);

    @BeforeEach
    void loadTreeAndGates() throws Exception {
        RealSkillData.load();
        NodeGates.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeGates.DATA_PATH)));
    }

    private static String anchorFoundGate(String volume) {
        return "gate_" + volume + "_anchor_found";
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
}
