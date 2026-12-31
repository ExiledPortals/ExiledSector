package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.report.NpcPaperFleets;
import exiledsector.skills.npc.report.NpcSampleFleets;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.unlock.NodeGates;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcBuildaroundQualificationTest {

    private static final String RUN_PROPERTY = "exiledsector.buildaroundQualification";
    private static final Path REPORT_FILE = Path.of("exiledsector-skill-tree", "target", "buildaround_qualification.txt");

    @Test
    @EnabledIfSystemProperty(named = RUN_PROPERTY, matches = "true")
    void writesHowManyKnownHullsOfEachFactionMeetEachBuildaroundSlot() throws Exception {
        StringBuilder report = new StringBuilder();
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            WormholeAnchorDefinitions.register(ProjectFiles.csvRows(WormholeAnchorDefinitions.DATA_PATH));
            NodeGates.register(ProjectFiles.readJson(ProjectFiles.gameFile(NodeGates.DATA_PATH)));
            report.append("== Node gates not met\n");
            appendNodeGates(report);
            appendSlots(report, fleets);
            NodeGates.register(new JSONObject());
            report.append("\n== Node gates met\n");
            appendNodeGates(report);
            appendSlots(report, fleets);
        }
        Path reportPath = ProjectFiles.projectRoot().resolve(REPORT_FILE);
        Files.createDirectories(reportPath.getParent());
        Files.writeString(reportPath, report.toString());
    }

    @Test
    void everyMarketFactionCanRollAnArchetypeAndEveryArchetypeCanBeRolled() throws Exception {
        assumeTrue(NpcSampleFleets.available());
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            WormholeAnchorDefinitions.register(ProjectFiles.csvRows(WormholeAnchorDefinitions.DATA_PATH));
            NodeGates.register(ProjectFiles.readJson(ProjectFiles.gameFile(NodeGates.DATA_PATH)));
            Set<String> marketFactionIds = fleets.factionIds().stream().filter(NpcFactionTech::isMarketFaction).collect(Collectors.toCollection(TreeSet::new));
            Set<String> rollingFactionIds = new TreeSet<>();
            List<String> archetypesNobodyRolls = new ArrayList<>();
            for (NpcElitePlan elitePlan : fleets.elitePlans()) {
                List<String> archetypeFactionIds = marketFactionIds.stream().filter(factionId -> fleets.isWithinReach(elitePlan, factionId)
                        && NpcEliteFleets.knowsHullsFor(elitePlan, fleets.knownCombatHulls(factionId), fleets.buildaroundCheck(factionId))).toList();
                rollingFactionIds.addAll(archetypeFactionIds);
                if (archetypeFactionIds.isEmpty()) {
                    archetypesNobodyRolls.add(elitePlan.id());
                }
            }

            assertFalse(marketFactionIds.isEmpty());
            assertEquals(marketFactionIds, rollingFactionIds);
            assertEquals(List.of(), archetypesNobodyRolls);
        }
    }

    private static void appendNodeGates(StringBuilder report) {
        for (NpcBuildaround buildaround : NpcBuildarounds.all()) {
            List<String> closedTypeIds = buildaround.nodes().stream().filter(node -> !node.ifEligible())
                    .filter(node -> NpcNodeFit.treeShortfall(node) != null)
                    .map(NpcRequiredNode::typeId).toList();
            report.append(buildaround.id()).append(closedTypeIds.isEmpty() ? ": usable" : ": UNUSABLE, closed " + closedTypeIds).append('\n');
            if (closedTypeIds.isEmpty()) {
                continue;
            }
            for (NpcBuildPlan buildPlan : NpcBuildPlans.all()) {
                Map<String, Float> targetBySlot = NpcPlanSlotAssignment.targetsOf(buildPlan);
                for (NpcPlanSlot slot : buildPlan.slots()) {
                    if (slot.buildaround(buildaround.id()) != null) {
                        float target = targetBySlot.get(slot.id());
                        boolean gatesPlan = !slot.share().optional() && target > 0f;
                        report.append("  ").append(buildPlan.id()).append('.').append(slot.id()).append(" target share ").append(target)
                                .append(gatesPlan ? ": plan STOPS ROLLING\n" : ": slot stays empty\n");
                    }
                }
            }
        }
    }

    private static void appendSlots(StringBuilder report, NpcPaperFleets fleets) {
        for (NpcElitePlan elitePlan : fleets.elitePlans()) {
            NpcBuildPlan buildPlan = NpcBuildPlans.byId(elitePlan.id());
            if (buildPlan == null) {
                continue;
            }
            Map<String, Float> targetBySlot = NpcPlanSlotAssignment.targetsOf(buildPlan);
            for (String factionId : fleets.factionIds().stream().filter(factionId -> fleets.isWithinReach(elitePlan, factionId)).sorted().toList()) {
                List<ShipHullSpecAPI> knownHulls = fleets.knownCombatHulls(factionId);
                NpcBuildaroundFit.HullCheck hullCheck = fleets.buildaroundCheck(factionId);
                boolean rolls = NpcEliteFleets.knowsHullsFor(elitePlan, knownHulls, hullCheck);
                report.append(elitePlan.id()).append(" / ").append(factionId).append(rolls ? ": rolls\n" : ": STOPS ROLLING\n");
                for (NpcPlanSlot slot : buildPlan.slots()) {
                    if (!slot.hasBuildarounds()) {
                        continue;
                    }
                    List<String> admitted = knownHulls.stream().filter(hullSpec -> slot.admits(NpcPlanHull.of(hullSpec)))
                            .map(ShipHullSpecAPI::getHullId).toList();
                    List<String> meeting = knownHulls.stream().filter(hullSpec -> NpcEliteFleets.slotTakes(slot, hullSpec, hullCheck))
                            .map(ShipHullSpecAPI::getHullId).toList();
                    List<String> buildaroundIds = slot.buildarounds().stream().map(weighted -> weighted.buildaround().id()).toList();
                    report.append("  ").append(slot.id()).append(" (").append(String.join(", ", buildaroundIds)).append(", target share ")
                            .append(targetBySlot.get(slot.id())).append(slot.share().optional() ? " optional" : "").append("): ")
                            .append(meeting.size()).append(" of ")
                            .append(admitted.size()).append(" hulls ").append(meeting).append('\n');
                    for (NpcWeightedBuildaround weighted : slot.buildarounds()) {
                        appendBuildaroundFit(report, fleets, factionId, knownHulls, slot, weighted.buildaround());
                    }
                }
            }
        }
    }

    private static void appendBuildaroundFit(StringBuilder report, NpcPaperFleets fleets, String factionId, List<ShipHullSpecAPI> knownHulls,
                                             NpcPlanSlot slot, NpcBuildaround buildaround) {
        List<ShipHullSpecAPI> admittedHulls = knownHulls.stream().filter(hullSpec -> slot.admits(NpcPlanHull.of(hullSpec))).toList();
        List<String> meeting = admittedHulls.stream()
                .filter(hullSpec -> NpcBuildaroundFit.meets(buildaround, hullSpec, fleets.palette(factionId), fleets.knownWings(factionId)))
                .map(ShipHullSpecAPI::getHullId).toList();
        report.append("    ").append(buildaround.id()).append(": ").append(meeting.size()).append(" hulls")
                .append(" usable ").append(NpcBuildaroundFit.usableShortfall(buildaround, fleets.knownWings(factionId)) == null)
                .append(", nodes fit ").append(admittedHulls.stream().filter(hullSpec -> NpcBuildaroundFit.nodesShortfall(buildaround, hullSpec) == null).count())
                .append(", wings fit ").append(admittedHulls.stream().filter(hullSpec -> NpcBuildaroundFit.wingsShortfall(buildaround, hullSpec) == null).count())
                .append(", weapons fit ").append(admittedHulls.stream().filter(hullSpec -> NpcBuildaroundFit.weaponsShortfall(buildaround.weaponRules(),
                        hullSpec, fleets.palette(factionId)) == null).count()).append('\n');
        List<String> ifEligibleTypeIds = buildaround.nodes().stream().filter(NpcRequiredNode::ifEligible).map(NpcRequiredNode::typeId).toList();
        for (ShipHullSpecAPI hullSpec : knownHulls) {
            List<String> takenIfEligible = NpcHullNodes.requiredTypeIds(buildaround, hullSpec).stream()
                    .filter(ifEligibleTypeIds::contains).toList();
            if (meeting.contains(hullSpec.getHullId()) && !takenIfEligible.isEmpty()) {
                report.append("      ").append(hullSpec.getHullId()).append(" also takes ").append(takenIfEligible).append('\n');
            }
        }
        admittedHulls.stream().filter(hullSpec -> NpcBuildaroundFit.nodesShortfall(buildaround, hullSpec) != null).findFirst().ifPresent(hullSpec -> {
            report.append("      ").append(hullSpec.getHullId()).append(" needs ").append(NpcRequiredTreePath.nodesNeeded(
                            NpcHullNodes.requiredTypeIds(buildaround, hullSpec), buildaround.rootTech(hullSpec)))
                    .append(" nodes of ").append(ShipLevelConfig.maxAllocatedNodesBesidesRoot()).append(", cannot take");
            for (NpcRequiredNode node : buildaround.nodes()) {
                if (NpcNodeFit.hullShortfall(node, hullSpec) != null) {
                    report.append(' ').append(node.typeId());
                }
            }
            report.append('\n');
        });
    }
}
