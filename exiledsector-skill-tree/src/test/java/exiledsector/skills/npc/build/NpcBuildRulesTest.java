package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.NpcArchetypes.Archetype;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.skills.tags.ThemeTags;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcBuildRulesTest {

    static final int NODE_COUNT = 40;
    static final List<String> PERSONALITIES = List.of("cautious", "steady", "aggressive", "reckless");
    static final String SAFETY_OVERRIDES = "safety_overrides";
    static final float VOLUME_GRANT_LEVEL_SHARE = 1f;
    private static final int BUILDS_PER_ARCHETYPE = 24;
    private static final int GRANT_FEED_BUILDS_PER_SHIP = 120;
    private static final float MIN_PAYOFF_REACH = 0.9f;
    private static final float MIN_DIRECTION_SHARE = 0.25f;

    @BeforeAll
    static void loadRealData() throws Exception {
        RealSkillData.load();
        NpcCohesionData.load();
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
            Tally tally = tally(archetype);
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

    private static Tally tally(Archetype archetype) {
        int payoffsReached = 0;
        int chargedNodes = 0;
        int directionNodes = 0;
        List<String> ruleBreaks = new ArrayList<>();
        for (int buildIndex = 0; buildIndex < BUILDS_PER_ARCHETYPE; buildIndex++) {
            String personality = PERSONALITIES.get(buildIndex % PERSONALITIES.size());
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.surveyed(NpcBuildRequestFixture.of(archetype.profile(), NODE_COUNT)
                    .build()).withPersonality(personality),
                    new Random(archetype.name().hashCode() * 31L + buildIndex));
            NpcRole role = build.roleId() == null ? null : NpcRoles.byId(build.roleId());
            ruleBreaks.addAll(ruleBreaks(archetype, build));
            if (reachedPayoff(build)) {
                payoffsReached++;
            }
            Set<String> focusKeys = role == null ? Set.of() : new HashSet<>(ThemeTags.allWithAncestors(role.focusKeys()));
            for (AllocatedNode allocated : chargedNodes(build)) {
                chargedNodes++;
                Set<String> keys = new HashSet<>(ThemeTags.allWithAncestors(NpcMomentum.linkKeys(allocated.effectiveType())));
                if (keys.stream().anyMatch(focusKeys::contains)) {
                    directionNodes++;
                }
            }
        }
        return new Tally(BUILDS_PER_ARCHETYPE, payoffsReached, chargedNodes, directionNodes, ruleBreaks);
    }

    static boolean reachedPayoff(NpcTreeBuild build) {
        return build.steps().stream().anyMatch(NpcBuildRulesTest::isPayoffStep);
    }

    static boolean isPayoffStep(NpcBuildStep step) {
        return NpcBuildStep.PAYOFF.equals(step.outcome()) || (NpcBuildStep.PAYOFF + NpcBuildStep.FREED_OP_SUFFIX).equals(step.outcome());
    }

    static List<AllocatedNode> chargedNodes(NpcTreeBuild build) {
        List<AllocatedNode> charged = new ArrayList<>();
        for (AllocatedNode allocated : AllocatedNode.of(build.shipData())) {
            SkillTier tier = allocated.node().getType().getTier();
            if (tier != SkillTier.ROOT && !tier.isWormhole() && !build.shipData().isFleetGranted(allocated.node().getId())) {
                charged.add(allocated);
            }
        }
        return charged;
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
        if (safetyOverrides && (archetype.hullFrame().fighterBays() > 0 || archetype.profile().hullSize() == HullSize.CAPITAL_SHIP)) {
            breaks.add(archetype.name() + " took " + SAFETY_OVERRIDES + " on a carrier or capital");
        }
        return breaks;
    }

    @Test
    void npcBuildsNeverTakeANeverTakenNodeAndAlwaysChooseARole() {
        List<String> problems = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            for (String personality : PERSONALITIES) {
                String label = archetype.name() + " / " + personality;
                NpcBuildRequest request = NpcBuildRequestFixture.of(archetype.profile(), NpcSkillTreeBuilder.MAX_NODE_COUNT).build()
                        .withPersonality(personality);
                NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.surveyed(request), new Random(label.hashCode()));
                if (build.roleId() == null) {
                    problems.add(label + ": no role");
                }
                for (String nodeId : build.shipData().getAllocatedNodeIds()) {
                    SkillNode node = SkillTree.get(nodeId);
                    String optionId = build.shipData().getChoiceSelection(nodeId);
                    SkillType option = optionId == null ? null : SkillTree.getType(optionId);
                    if (NpcNodeTags.neverTakenBy(node.getType(), archetype.profile(), archetype.surveyedWeaponShare())
                            || NpcNodeTags.neverTakenBy(option, archetype.profile(), archetype.surveyedWeaponShare())) {
                        problems.add(label + ": took " + nodeId);
                    }
                }
            }
        }

        assertEquals(List.of(), problems);
    }

    @Test
    void treesTakeMoreOfTheNodesTheirVolumeGrantsFeedThanTheSameShipsWithoutThem() {
        int fedWithGrants = 0;
        int fedWithout = 0;
        for (Map.Entry<String, String> shipAndVolume : Map.of("capital_carrier", "sindrian_dictat", "cruiser_hightech", "persean_league").entrySet()) {
            Archetype archetype = NpcArchetypes.named(shipAndVolume.getKey());
            NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(NODE_COUNT).build());
            NpcVolumeGrants.Picks picks = NpcVolumeGrants.pick(shipAndVolume.getValue(), request, VOLUME_GRANT_LEVEL_SHARE, new Random(1L));
            Set<String> fedTypeIds = new TreeSet<>();
            picks.nodeIds().forEach(nodeId -> fedTypeIds.addAll(NpcSynergies.fedBy(SkillTree.get(nodeId).getType().getId()).keySet()));
            assertFalse(fedTypeIds.isEmpty(), String.valueOf(picks));
            for (int buildIndex = 0; buildIndex < GRANT_FEED_BUILDS_PER_SHIP; buildIndex++) {
                fedWithGrants += fedNodes(NpcSkillTreeBuilder.generate(request.withMoreGrants(picks.nodeIds()), new Random(buildIndex)), fedTypeIds);
                fedWithout += fedNodes(NpcSkillTreeBuilder.generate(request, new Random(buildIndex)), fedTypeIds);
            }
        }

        assertTrue(fedWithGrants > fedWithout, fedWithGrants + " fed nodes with the grants, " + fedWithout + " without");
    }

    private static int fedNodes(NpcTreeBuild build, Set<String> fedTypeIds) {
        int fed = 0;
        for (AllocatedNode allocated : chargedNodes(build)) {
            fed += fedTypeIds.contains(allocated.effectiveType().getId()) ? 1 : 0;
        }
        return fed;
    }
}
