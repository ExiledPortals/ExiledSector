package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.build.NpcArchetypes.Archetype;
import exiledsector.skills.npc.flux.NpcFluxReport;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.testkit.TestGame;
import org.json.JSONException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcCohesionReportTest {

    private static final int BUILDS_PER_ARCHETYPE = 24;
    private static final int NODE_COUNT = 40;
    private static final float MIN_PAYOFF_REACH = 0.9f;
    private static final float MIN_DIRECTION_SHARE = 0.25f;
    private static final List<String> PERSONALITIES = List.of("cautious", "steady", "aggressive", "reckless");
    private static final String SAFETY_OVERRIDES = "safety_overrides";
    private static final Set<String> TARGETING_CORES = Set.of("integrated_targeting_unit", "dedicated_targeting_core", "unified_targeting_core");
    private static final List<Integer> REPORT_NODE_COUNTS = List.of(15, 25, 40, 60);
    private static final int REPORT_BUILDS_PER_CELL = 12;
    private static final Path REPORT_FILE = Path.of("target", "npc-cohesion-report.txt");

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

    private static boolean reachedPayoff(NpcTreeBuild build) {
        return build.steps().stream().anyMatch(NpcCohesionReportTest::isPayoffStep);
    }

    private static boolean isPayoffStep(NpcBuildStep step) {
        return NpcBuildStep.PAYOFF.equals(step.outcome()) || (NpcBuildStep.PAYOFF + NpcBuildStep.FREED_OP_SUFFIX).equals(step.outcome());
    }

    private static List<AllocatedNode> chargedNodes(NpcTreeBuild build) {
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

    private static final class IdentityTally {

        private int builds;
        private int payoffsReached;
        private int chargedNodes;
        private int identityNodes;
        private int goalsOffIdentity;
        private int travelNodes;
        private int affinityNodes;
        private int safetyOverridesBuilds;
        private int safetyOverridesWithTargetingCore;
        private int otherBuilds;
        private int otherWithTargetingCore;
        private int namedPayoffs;
        private int payoffsOffIdentity;
        private int allocatedSafetyOverrides;
        private final Map<String, Integer> buildsByIdentity = new TreeMap<>();
        private int fluxMeasured;
        private float fluxBefore;
        private float fluxAfter;
        private float mountWeightLeft;

        void measured(NpcFluxReport.Measure measure) {
            if (measure != null) {
                fluxMeasured++;
                fluxBefore += measure.fluxBefore();
                fluxAfter += measure.fluxAfter();
                mountWeightLeft += measure.mountWeightLeft();
            }
        }

        void add(IdentityTally other) {
            builds += other.builds;
            payoffsReached += other.payoffsReached;
            chargedNodes += other.chargedNodes;
            identityNodes += other.identityNodes;
            goalsOffIdentity += other.goalsOffIdentity;
            travelNodes += other.travelNodes;
            affinityNodes += other.affinityNodes;
            safetyOverridesBuilds += other.safetyOverridesBuilds;
            safetyOverridesWithTargetingCore += other.safetyOverridesWithTargetingCore;
            otherBuilds += other.otherBuilds;
            otherWithTargetingCore += other.otherWithTargetingCore;
            namedPayoffs += other.namedPayoffs;
            payoffsOffIdentity += other.payoffsOffIdentity;
            allocatedSafetyOverrides += other.allocatedSafetyOverrides;
            fluxMeasured += other.fluxMeasured;
            fluxBefore += other.fluxBefore;
            fluxAfter += other.fluxAfter;
            mountWeightLeft += other.mountWeightLeft;
        }

        String identities() {
            List<Map.Entry<String, Integer>> counted = new ArrayList<>(buildsByIdentity.entrySet());
            counted.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
            StringJoiner joined = new StringJoiner("; ");
            counted.forEach(entry -> joined.add(entry.getValue() + "x " + entry.getKey()));
            return joined.toString();
        }

        String row(String label, int nodeCount) {
            return String.format("%-30s %3d  %5s  %5.2f  %5s  %5s  %5s  %7s  %5s  %5s  %5s  %5s  %5s  %5s  %s", label, nodeCount, percent(identityNodes, chargedNodes),
                    goalsOffIdentity / (float) Math.max(1, builds), percent(affinityNodes, travelNodes), percent(otherWithTargetingCore, otherBuilds),
                    safetyOverridesBuilds + "/" + allocatedSafetyOverrides, safetyOverridesWithTargetingCore + "/" + safetyOverridesBuilds,
                    percent(payoffsReached, builds), percent(namedPayoffs, builds), percent(payoffsOffIdentity, payoffsReached), averageOf(fluxBefore),
                    averageOf(fluxAfter), fluxMeasured == 0 ? "-" : Math.round(100f * mountWeightLeft / fluxMeasured) + "%", identities());
        }

        private String averageOf(float summed) {
            return fluxMeasured == 0 ? "-" : String.format("%.2f", summed / fluxMeasured);
        }

        private static String percent(int part, int whole) {
            return whole == 0 ? "-" : Math.round(100f * part / whole) + "%";
        }
    }

    @Test
    void reportsIdentityTravelAndTargetingCoresPerArchetypeAndNodeCount() throws IOException {
        List<String> lines = new ArrayList<>();
        Map<String, NpcFluxReport.Measure> fluxByArchetype = fluxMeasures();
        lines.add(String.format("%-30s %3s  %5s  %5s  %5s  %5s  %5s  %7s  %5s  %5s  %5s  %5s  %5s  %5s  %s", "archetype", "n", "ident", "offG", "affin", "tc",
                "so", "so tc", "payof", "named", "offPf", "fluxB", "fluxA", "mount", "identities"));
        List<String> safetyOverridesWithTargetingCore = new ArrayList<>();
        List<String> safetyOverridesMismatches = new ArrayList<>();
        for (int nodeCount : REPORT_NODE_COUNTS) {
            IdentityTally total = new IdentityTally();
            for (Archetype archetype : NpcArchetypes.ALL) {
                IdentityTally tally = identityTally(archetype, nodeCount);
                tally.measured(fluxByArchetype.get(archetype.name()));
                total.add(tally);
                lines.add(tally.row(archetype.name(), nodeCount));
                if (tally.safetyOverridesWithTargetingCore > 0) {
                    safetyOverridesWithTargetingCore.add(archetype.name() + " at " + nodeCount);
                }
                if (tally.safetyOverridesBuilds != tally.allocatedSafetyOverrides) {
                    safetyOverridesMismatches.add(archetype.name() + " at " + nodeCount);
                }
            }
            lines.add(total.row("all", nodeCount));
            lines.add("");
        }
        Files.createDirectories(REPORT_FILE.getParent());
        Files.write(REPORT_FILE, lines, StandardCharsets.UTF_8);
        lines.forEach(System.out::println);

        assertTrue(Files.exists(REPORT_FILE));
        assertEquals(List.of(), safetyOverridesWithTargetingCore);
        assertEquals(List.of(), safetyOverridesMismatches);
    }

    private static Map<String, NpcFluxReport.Measure> fluxMeasures() throws IOException {
        Map<String, NpcFluxReport.Measure> fluxByArchetype = new HashMap<>();
        if (!VanillaWeaponData.available()) {
            return fluxByArchetype;
        }
        try (TestGame game = TestGame.open()) {
            NpcFluxReport fluxReport = NpcFluxReport.load(game);
            for (Archetype archetype : NpcArchetypes.ALL) {
                NpcFluxReport.Measure measure = fluxReport.measure(archetype.variantId(),
                        NpcBuildIdentity.focusOf(archetype.weaponShare(), archetype.hullFrame()), archetype.profile().phaseHull());
                if (measure != null) {
                    fluxByArchetype.put(archetype.name(), measure);
                }
            }
        } catch (JSONException e) {
            throw new IOException(e);
        }
        return fluxByArchetype;
    }

    private static IdentityTally identityTally(Archetype archetype, int nodeCount) {
        List<String> factions = factions();
        IdentityTally tally = new IdentityTally();
        for (int buildIndex = 0; buildIndex < REPORT_BUILDS_PER_CELL; buildIndex++) {
            String faction = factions.get(buildIndex % factions.size());
            String personality = PERSONALITIES.get(buildIndex % PERSONALITIES.size());
            long seed = archetype.name().hashCode() * 131L + nodeCount * 17L + buildIndex;
            NpcBuildRequest request = archetype.fitted(archetype.requestWithHullMods(nodeCount).factionVolume(faction)
                    .factionAnchorItemId(NpcTestAnchors.idFor(faction)).build()).withPersonality(personality);
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(request, new Random(seed));
            NpcBuildIdentity identity = identityOf(archetype, build, seed);
            tally.builds++;
            tally.payoffsReached += reachedPayoff(build) ? 1 : 0;
            SkillType payoffType = payoffType(build);
            NpcRole role = build.roleId() == null ? null : NpcRoles.byId(build.roleId());
            tally.namedPayoffs += payoffType != null && role != null && role.isPayoff(payoffType.getId()) ? 1 : 0;
            tally.payoffsOffIdentity += payoffType != null && offIdentity(identity, payoffType) ? 1 : 0;
            tally.buildsByIdentity.merge(identity.describe(), 1, Integer::sum);
            boolean targetingCore = false;
            boolean safetyOverridesNode = AllocatedNode.of(build.shipData()).stream()
                    .anyMatch(allocated -> SAFETY_OVERRIDES.equals(allocated.effectiveType().getId()));
            for (AllocatedNode allocated : chargedNodes(build)) {
                SkillType type = allocated.effectiveType();
                boolean goal = NpcGoalTier.isGoal(allocated.node().getType().getTier());
                tally.chargedNodes++;
                tally.identityNodes += onIdentity(identity, type) ? 1 : 0;
                if (goal) {
                    tally.goalsOffIdentity += offIdentity(identity, type) ? 1 : 0;
                } else {
                    tally.travelNodes++;
                    tally.affinityNodes += isAffinityNode(type) ? 1 : 0;
                }
                targetingCore |= TARGETING_CORES.contains(type.getId());
            }
            tally.allocatedSafetyOverrides += safetyOverridesNode ? 1 : 0;
            if (identity.safetyOverrides()) {
                tally.safetyOverridesBuilds++;
                tally.safetyOverridesWithTargetingCore += targetingCore ? 1 : 0;
            } else {
                tally.otherBuilds++;
                tally.otherWithTargetingCore += targetingCore ? 1 : 0;
            }
        }
        return tally;
    }

    private static boolean onIdentity(NpcBuildIdentity identity, SkillType type) {
        NpcBuildIdentity.FamilyFit familyFit = identity.familyFit(type);
        return familyFit == NpcBuildIdentity.FamilyFit.FOCUS || familyFit == NpcBuildIdentity.FamilyFit.SUPPLEMENT
                || identity.layerFit(type) == NpcBuildIdentity.Fit.ON || identity.bandFit(type) == NpcBuildIdentity.Fit.ON;
    }

    private static boolean offIdentity(NpcBuildIdentity identity, SkillType type) {
        return identity.familyFit(type) == NpcBuildIdentity.FamilyFit.OFF_FOCUS || identity.layerFit(type) == NpcBuildIdentity.Fit.OFF
                || identity.bandFit(type) == NpcBuildIdentity.Fit.OFF;
    }

    private static NpcBuildIdentity identityOf(Archetype archetype, NpcTreeBuild build, long seed) {
        if (build.identity() != null) {
            return build.identity();
        }
        NpcRole role = build.roleId() == null ? null : NpcRoles.byId(build.roleId());
        boolean safetyOverrides = chargedNodes(build).stream().anyMatch(allocated -> SAFETY_OVERRIDES.equals(allocated.effectiveType().getId()));
        return NpcBuildIdentity.focusOf(archetype.weaponShare(), archetype.hullFrame())
                .withRole(role, archetype.profile(), safetyOverrides, new Random(seed), NpcSupplements.Source.NO_GAPS);
    }

    private static SkillType payoffType(NpcTreeBuild build) {
        for (NpcBuildStep step : build.steps()) {
            if (isPayoffStep(step)) {
                String optionId = build.shipData().getChoiceSelection(step.nodeId());
                return optionId == null ? SkillTree.get(step.nodeId()).getType() : SkillTree.getType(optionId);
            }
        }
        return null;
    }

    private static boolean isAffinityNode(SkillType type) {
        List<SkillTypeEffect> effects = type.getEffects();
        return !effects.isEmpty() && effects.stream().allMatch(effect -> AffinitySteps.feedsAffinityTotals(effect.effect()));
    }
}
