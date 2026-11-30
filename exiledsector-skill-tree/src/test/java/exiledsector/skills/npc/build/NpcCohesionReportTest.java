package exiledsector.skills.npc.build;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.build.NpcArchetypes.Archetype;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.ThemeTags;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcCohesionReportTest {

    private static final int BUILDS_PER_ARCHETYPE = 24;
    private static final int NODE_COUNT = 40;
    static final float MIN_PAYOFF_REACH = 0.9f;
    static final float MIN_DIRECTION_SHARE = 0.25f;
    private static final List<String> PERSONALITIES = List.of("cautious", "steady", "aggressive", "reckless");
    private static final String SAFETY_OVERRIDES = "safety_overrides";

    @BeforeAll
    static void loadRealData() throws Exception {
        RealSkillData.load();
        NpcTestAnchors.install();
        NpcCohesionData.load();
    }

    @AfterAll
    static void clear() {
        NpcCohesionData.clear();
        NpcTestAnchors.uninstall();
        RealSkillData.clear();
    }

    private record Tally(Map<String, Integer> roleCounts, int builds, int payoffsReached, int chargedNodes, int directionNodes,
                         int factionNodes, int goalNodes, int topKeyGoalNodes, Map<String, Map<String, Integer>> roleCountsByPersonality,
                         List<String> ruleBreaks) {

        float payoffReach() {
            return payoffsReached / (float) Math.max(1, builds);
        }

        float directionShare() {
            return directionNodes / (float) Math.max(1, chargedNodes);
        }

        float factionShare() {
            return factionNodes / (float) Math.max(1, chargedNodes);
        }

        float concentration() {
            return topKeyGoalNodes / (float) Math.max(1, goalNodes);
        }
    }

    @Test
    void buildsReachTheirPayoffAndKeepPartOfTheBudgetOnTheirDirection() {
        List<String> factions = new ArrayList<>();
        factions.add(null);
        factions.addAll(SkillTags.FACTION_VOLUMES);
        StringBuilder report = new StringBuilder(String.format("%-26s %-44s %7s %9s %8s %8s%n",
                "archetype", "roles", "payoff", "direction", "faction", "focused"));
        int builds = 0;
        int payoffs = 0;
        int charged = 0;
        int direction = 0;
        Map<String, Map<String, Integer>> roleCountsByPersonality = new TreeMap<>();
        List<String> ruleBreaks = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            Tally tally = tally(archetype, factions);
            tally.roleCountsByPersonality().forEach((personality, counts) -> counts.forEach((roleId, count) ->
                    roleCountsByPersonality.computeIfAbsent(personality, key -> new TreeMap<>()).merge(roleId, count, Integer::sum)));
            ruleBreaks.addAll(tally.ruleBreaks());
            builds += tally.builds();
            payoffs += tally.payoffsReached();
            charged += tally.chargedNodes();
            direction += tally.directionNodes();
            report.append(String.format("%-26s %-44s %6.0f%% %8.0f%% %7.0f%% %7.0f%%%n", archetype.name(), tally.roleCounts(),
                    100 * tally.payoffReach(), 100 * tally.directionShare(), 100 * tally.factionShare(), 100 * tally.concentration()));
        }
        float payoffReach = payoffs / (float) builds;
        float directionShare = direction / (float) charged;
        report.append(String.format("all: payoff %.0f%%, direction %.0f%%%n", 100 * payoffReach, 100 * directionShare));
        roleCountsByPersonality.forEach((personality, counts) -> report.append(String.format("%-11s %s%n", personality, counts)));
        ruleBreaks.forEach(ruleBreak -> report.append("rule broken: ").append(ruleBreak).append(System.lineSeparator()));
        System.out.println(report);

        assertTrue(ruleBreaks.isEmpty(), report.toString());

        assertTrue(payoffReach >= MIN_PAYOFF_REACH, report.toString());
        assertTrue(directionShare >= MIN_DIRECTION_SHARE, report.toString());
    }

    private static Tally tally(Archetype archetype, List<String> factions) {
        Map<String, Integer> roleCounts = new TreeMap<>();
        int payoffsReached = 0;
        int chargedNodes = 0;
        int directionNodes = 0;
        int factionNodes = 0;
        int goalNodes = 0;
        int topKeyGoalNodes = 0;
        Map<String, Map<String, Integer>> roleCountsByPersonality = new TreeMap<>();
        List<String> ruleBreaks = new ArrayList<>();
        for (int buildIndex = 0; buildIndex < BUILDS_PER_ARCHETYPE; buildIndex++) {
            String faction = factions.get(buildIndex % factions.size());
            String personality = PERSONALITIES.get(buildIndex % PERSONALITIES.size());
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.fitted(new NpcBuildRequest(archetype.profile(), null, faction, NpcHullMods.NONE,
                    NpcFreedOp.NONE, NODE_COUNT, NpcTestAnchors.idFor(faction))).withPersonality(personality),
                    new Random(archetype.name().hashCode() * 31L + buildIndex));
            NpcRole role = build.roleId() == null ? null : NpcRoles.byId(build.roleId());
            String roleId = build.roleId() == null ? "none" : build.roleId();
            roleCounts.merge(roleId, 1, Integer::sum);
            roleCountsByPersonality.computeIfAbsent(personality, key -> new TreeMap<>()).merge(roleId, 1, Integer::sum);
            ruleBreaks.addAll(ruleBreaks(archetype, build));
            if (build.steps().stream().anyMatch(step -> NpcBuildStep.PAYOFF.equals(step.outcome()))) {
                payoffsReached++;
            }
            Set<String> focusKeys = role == null ? Set.of() : new HashSet<>(ThemeTags.allWithAncestors(role.focusKeys()));
            Map<String, Integer> goalNodesByKey = new HashMap<>();
            int buildGoalNodes = 0;
            for (AllocatedNode allocated : AllocatedNode.of(build.shipData())) {
                SkillNode node = allocated.node();
                if (node.getType().getTier() == SkillTier.ROOT || build.shipData().isFleetGranted(node.getId())) {
                    continue;
                }
                chargedNodes++;
                Set<String> keys = new HashSet<>(ThemeTags.allWithAncestors(NpcMomentum.linkKeys(allocated.effectiveType())));
                if (keys.stream().anyMatch(focusKeys::contains)) {
                    directionNodes++;
                }
                if (faction != null && faction.equals(node.getVolume())) {
                    factionNodes++;
                }
                if (NpcGoalTier.isGoal(node.getType().getTier())) {
                    buildGoalNodes++;
                    NpcMomentum.linkKeys(allocated.effectiveType()).forEach(key -> goalNodesByKey.merge(key, 1, Integer::sum));
                }
            }
            goalNodes += buildGoalNodes;
            topKeyGoalNodes += goalNodesByKey.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        }
        return new Tally(roleCounts, BUILDS_PER_ARCHETYPE, payoffsReached, chargedNodes, directionNodes, factionNodes, goalNodes, topKeyGoalNodes,
                roleCountsByPersonality, ruleBreaks);
    }

    private static List<String> ruleBreaks(Archetype archetype, NpcTreeBuild build) {
        List<SkillType> goalTypes = new ArrayList<>();
        for (AllocatedNode allocated : AllocatedNode.of(build.shipData())) {
            if (NpcGoalTier.isGoal(allocated.node().getType().getTier()) && !build.shipData().isFleetGranted(allocated.node().getId())) {
                goalTypes.add(allocated.effectiveType());
            }
        }
        List<String> breaks = new ArrayList<>();
        for (int i = 0; i < goalTypes.size(); i++) {
            for (int j = i + 1; j < goalTypes.size(); j++) {
                if (NpcNodeTags.opposed(goalTypes.get(i), goalTypes.get(j))) {
                    breaks.add(archetype.name() + " took " + goalTypes.get(i).getId() + " with " + goalTypes.get(j).getId());
                }
            }
        }
        boolean safetyOverrides = goalTypes.stream().anyMatch(type -> SAFETY_OVERRIDES.equals(type.getId()));
        if (safetyOverrides && (archetype.profile().fighterBays() > 0 || archetype.profile().hullSize() == HullSize.CAPITAL_SHIP)) {
            breaks.add(archetype.name() + " took " + SAFETY_OVERRIDES + " on a carrier or capital");
        }
        return breaks;
    }
}
