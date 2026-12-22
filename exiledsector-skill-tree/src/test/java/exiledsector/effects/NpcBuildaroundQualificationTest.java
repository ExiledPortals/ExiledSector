package exiledsector.effects;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.skills.npc.plan.NpcBuildaroundFit;
import exiledsector.skills.npc.plan.NpcPlanHull;
import exiledsector.skills.npc.plan.NpcPlanSlot;
import exiledsector.skills.npc.plan.NpcPlanSlotAssignment;
import exiledsector.skills.npc.plan.NpcRequiredNode;
import exiledsector.skills.progression.ShipLevelConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

class NpcBuildaroundQualificationTest {

    private static final String RUN_PROPERTY = "exiledsector.buildaroundQualification";
    private static final Path REPORT_FILE = Path.of("exiledsector-skill-tree", "target", "buildaround_qualification.txt");

    @Test
    @EnabledIfSystemProperty(named = RUN_PROPERTY, matches = "true")
    void writesHowManyKnownHullsOfEachFactionMeetEachBuildaroundSlot() throws Exception {
        StringBuilder report = new StringBuilder();
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            WormholeAnchorDefinitions.register(ProjectFiles.csvRows(WormholeAnchorDefinitions.DATA_PATH));
            for (NpcElitePlan elitePlan : fleets.elitePlans()) {
                NpcBuildPlan buildPlan = NpcBuildPlans.byId(elitePlan.id());
                if (buildPlan == null) {
                    continue;
                }
                Map<String, NpcPlanSlotAssignment.SlotBounds> boundsBySlot = NpcPlanSlotAssignment.boundsOf(buildPlan);
                for (String factionId : elitePlan.factionWeights().keySet().stream().sorted().toList()) {
                    if (NpcElitePlan.ANY_FACTION.equals(factionId) || fleets.knownCombatHulls(factionId).isEmpty()) {
                        report.append(elitePlan.id()).append(" / ").append(factionId).append(": not a faction the paper fleets know\n");
                        continue;
                    }
                    List<ShipHullSpecAPI> knownHulls = fleets.knownCombatHulls(factionId);
                    NpcBuildaroundFit.HullCheck hullCheck = fleets.buildaroundCheck(factionId);
                    boolean rolls = NpcEliteFleets.knowsHullsFor(elitePlan, knownHulls, hullCheck);
                    report.append(elitePlan.id()).append(" / ").append(factionId).append(rolls ? ": rolls\n" : ": STOPS ROLLING\n");
                    for (NpcPlanSlot slot : buildPlan.slots()) {
                        if (slot.buildaround() == null) {
                            continue;
                        }
                        List<String> admitted = knownHulls.stream().filter(hullSpec -> slot.admits(NpcPlanHull.of(hullSpec)))
                                .map(ShipHullSpecAPI::getHullId).toList();
                        List<String> meeting = knownHulls.stream().filter(hullSpec -> NpcEliteFleets.slotTakes(slot, hullSpec, hullCheck))
                                .map(ShipHullSpecAPI::getHullId).toList();
                        report.append("  ").append(slot.id()).append(" (").append(slot.buildaround().id()).append(", min share ")
                                .append(boundsBySlot.get(slot.id()).min()).append("): ").append(meeting.size()).append(" of ")
                                .append(admitted.size()).append(" hulls ").append(meeting);
                        NpcBuildaround buildaround = slot.buildaround();
                        List<ShipHullSpecAPI> admittedHulls = knownHulls.stream().filter(hullSpec -> slot.admits(NpcPlanHull.of(hullSpec))).toList();
                        report.append(" usable ").append(NpcBuildaroundFit.usable(buildaround, fleets.knownWings(factionId)))
                                .append(", nodes fit ").append(admittedHulls.stream().filter(hullSpec -> NpcBuildaroundFit.nodesFit(buildaround, hullSpec)).count())
                                .append(", wings fit ").append(admittedHulls.stream().filter(hullSpec -> NpcBuildaroundFit.wingsFit(buildaround, hullSpec)).count())
                                .append(", weapons fit ").append(admittedHulls.stream().filter(hullSpec -> NpcBuildaroundFit.weaponsFit(buildaround.weaponRules(),
                                        hullSpec, fleets.palette(factionId))).count()).append('\n');
                        admittedHulls.stream().filter(hullSpec -> !NpcBuildaroundFit.nodesFit(buildaround, hullSpec)).findFirst().ifPresent(hullSpec -> {
                            report.append("    ").append(hullSpec.getHullId()).append(" needs ").append(NpcBuildaroundFit.nodesNeeded(buildaround, hullSpec))
                                    .append(" nodes of ").append(ShipLevelConfig.maxAllocatedNodesBesidesRoot()).append(", cannot take");
                            for (NpcRequiredNode node : buildaround.nodes()) {
                                NpcBuildaround single = new NpcBuildaround(node.typeId(), List.of(node), List.of(), null, null, Map.of(), Map.of());
                                if (!NpcBuildaroundFit.nodesFit(single, hullSpec)) {
                                    report.append(' ').append(node.typeId());
                                }
                            }
                            report.append('\n');
                        });
                    }
                }
            }
        }
        Path reportPath = ProjectFiles.projectRoot().resolve(REPORT_FILE);
        Files.createDirectories(reportPath.getParent());
        Files.writeString(reportPath, report.toString());
    }
}
