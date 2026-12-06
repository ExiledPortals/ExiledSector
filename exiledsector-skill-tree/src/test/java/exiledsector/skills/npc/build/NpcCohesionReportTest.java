package exiledsector.skills.npc.build;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.build.NpcArchetypes.Archetype;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.ThemeTags;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcCohesionReportTest {

    private static final int BUILDS_PER_ARCHETYPE = 24;
    private static final int NODE_COUNT = 40;
    private static final float MIN_PAYOFF_REACH = 0.9f;
    private static final float MIN_DIRECTION_SHARE = 0.25f;
    private static final List<String> PERSONALITIES = List.of("cautious", "steady", "aggressive", "reckless");
    private static final String SAFETY_OVERRIDES = "safety_overrides";

    @BeforeAll
    static void loadRealData() throws Exception {
        RealSkillData.load();
        NpcTestAnchors.install();
        NpcCohesionData.load();
    }

    private static List<String> factions() {
        List<String> factions = new ArrayList<>();
        factions.add(null);
        factions.addAll(SkillTags.FACTION_VOLUMES);
        return factions;
    }

    private record Tally(int builds, int payoffsReached, int chargedNodes, int directionNodes, List<String> ruleBreaks) {
    }

    @Test
    void buildsReachTheirPayoffAndKeepPartOfTheBudgetOnTheirDirection() {
        int builds = 0;
        int payoffs = 0;
        int charged = 0;
        int direction = 0;
        List<String> ruleBreaks = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            Tally tally = tally(archetype, factions());
            ruleBreaks.addAll(tally.ruleBreaks());
            builds += tally.builds();
            payoffs += tally.payoffsReached();
            charged += tally.chargedNodes();
            direction += tally.directionNodes();
        }
        float payoffReach = payoffs / (float) builds;
        float directionShare = direction / (float) charged;

        assertEquals(List.of(), ruleBreaks);
        assertTrue(payoffReach >= MIN_PAYOFF_REACH, "payoff reached in " + payoffReach + " of builds");
        assertTrue(directionShare >= MIN_DIRECTION_SHARE, "direction share " + directionShare);
    }

    private static Tally tally(Archetype archetype, List<String> factions) {
        int payoffsReached = 0;
        int chargedNodes = 0;
        int directionNodes = 0;
        List<String> ruleBreaks = new ArrayList<>();
        for (int buildIndex = 0; buildIndex < BUILDS_PER_ARCHETYPE; buildIndex++) {
            String faction = factions.get(buildIndex % factions.size());
            String personality = PERSONALITIES.get(buildIndex % PERSONALITIES.size());
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.fitted(NpcBuildRequestFixture.of(archetype.profile(), NODE_COUNT)
                    .factionVolume(faction).factionAnchorItemId(NpcTestAnchors.idFor(faction)).build()).withPersonality(personality),
                    new Random(archetype.name().hashCode() * 31L + buildIndex));
            NpcRole role = build.roleId() == null ? null : NpcRoles.byId(build.roleId());
            ruleBreaks.addAll(ruleBreaks(archetype, build));
            if (build.steps().stream().anyMatch(step -> NpcBuildStep.PAYOFF.equals(step.outcome()))) {
                payoffsReached++;
            }
            Set<String> focusKeys = role == null ? Set.of() : new HashSet<>(ThemeTags.allWithAncestors(role.focusKeys()));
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
            }
        }
        return new Tally(BUILDS_PER_ARCHETYPE, payoffsReached, chargedNodes, directionNodes, ruleBreaks);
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

    @Test
    void npcBuildsNeverTakeANeverTakenNodeAndAlwaysChooseARole() {
        List<String> problems = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            for (String faction : factions()) {
                String label = archetype.name() + " / " + faction;
                NpcBuildRequest request = NpcBuildRequestFixture.of(archetype.profile(), NpcSkillTreeBuilder.MAX_NODE_COUNT)
                        .factionVolume(faction).factionAnchorItemId(NpcTestAnchors.idFor(faction)).build();
                NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.fitted(request), new Random(label.hashCode()));
                if (build.roleId() == null) {
                    problems.add(label + ": no role");
                }
                for (String nodeId : build.shipData().getAllocatedNodeIds()) {
                    SkillNode node = SkillTree.get(nodeId);
                    String optionId = build.shipData().getChoiceSelection(nodeId);
                    SkillType option = optionId == null ? null : SkillTree.getType(optionId);
                    if (NpcNodeTags.neverTaken(node.getType()) || NpcNodeTags.neverTaken(option)) {
                        problems.add(label + ": took " + nodeId);
                    }
                }
            }
        }

        assertEquals(List.of(), problems);
    }
}
