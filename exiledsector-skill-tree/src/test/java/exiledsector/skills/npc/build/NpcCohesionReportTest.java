package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.audit.NpcFleetAuditReport;
import exiledsector.skills.npc.build.NpcArchetypes.Archetype;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.flux.NpcFluxReport;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.skills.npc.weapon.NpcJobGap;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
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
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcCohesionReportTest {

    private static final int BUILDS_PER_ARCHETYPE = 24;
    private static final int GRANT_FEED_BUILDS_PER_SHIP = 120;
    private static final int NODE_COUNT = 40;
    private static final float MIN_PAYOFF_REACH = 0.9f;
    private static final float MIN_DIRECTION_SHARE = 0.25f;
    private static final List<String> PERSONALITIES = List.of("cautious", "steady", "aggressive", "reckless");
    private static final String SAFETY_OVERRIDES = "safety_overrides";
    private static final Set<String> TARGETING_CORES = Set.of("integrated_targeting_unit", "dedicated_targeting_core", "unified_targeting_core");
    private static final List<Integer> REPORT_NODE_COUNTS = List.of(15, 25, 40, 60);
    private static final int REPORT_BUILDS_PER_CELL = 12;
    private static final Path REPORT_FILE = Path.of("target", "npc-cohesion-report.txt");
    private static final Path VOLUME_GRANT_REPORT_FILE = Path.of("target", "npc-volume-grant-report.txt");
    private static final Path FLEET_AUDIT_REPORT_FILE = Path.of("target", "npc-fleet-audit-report.txt");
    private static final float VOLUME_GRANT_LEVEL_SHARE = 1f;
    private static final Path QUALITY_REPORT_FILE = Path.of("target", "npc-quality-report.txt");
    private static final String GENERAL_GRANT_REASON = "general";
    private static final String FIRST_GRANT_REASON = "first";
    private static final Path FLUX_REPORT_FILE = Path.of("target", "npc-flux-balance-report.txt");
    private static final Path SUPPLEMENT_REPORT_FILE = Path.of("target", "npc-supplement-report.txt");
    private static final int QUALITY_BUILDS_PER_CELL = 8;
    private static final float UTILITY_POWER = NpcNodeTags.POWER_SCALE.get(0);
    private static final float BUILD_DEFINING_POWER = NpcNodeTags.POWER_SCALE.get(NpcNodeTags.POWER_SCALE.size() - 1);
    private static final List<String> IDENTITY_LEGEND = List.of(
            "Shares of charged nodes. ident: on the identity (focus, supplement, layer or band). focus: the least-served main focus family's share "
                    + "/ its minimum share. layer: on the defence layer. supp: supplement nodes (cap 15%). conv: allocated by hull mod conversion "
                    + "(paths included). offG: off-identity goals per build, hull mod conversions left out (they replace the ship's own hull mods). "
                    + "affin: affinity nodes' share of travel. tc: builds the targeting core rule covers (not Safety "
                    + "Overrides, pure carrier or phase) with a targeting core; tcAll: every non-Safety Overrides build. so: Safety Overrides builds / builds with the node; so tc: Safety Overrides builds with a targeting core. "
                    + "payof: payoff reached; named: a role-named payoff; offPf: payoffs off the identity. fluxB/fluxA: the stock variant's weapon "
                    + "flux over dissipation before and after flux balance (faction quality, line job), mount: mount weight left fitted.",
            "");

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
        private int gunBuilds;
        private int gunBuildsWithTargetingCore;
        private int namedPayoffs;
        private int payoffsOffIdentity;
        private int allocatedSafetyOverrides;
        private int conversionNodes;
        private int supplementNodes;
        private int layerNodes;
        private int focusBuilds;
        private float leastFocusShare;
        private float focusMinimumShare;
        private final Map<String, Integer> buildsByIdentity = new TreeMap<>();
        private int fluxMeasured;
        private float fluxBefore;
        private float fluxAfter;
        private float mountWeightLeft;

        void count(NpcTreeBuild build, NpcBuildIdentity identity) {
            builds++;
            payoffsReached += reachedPayoff(build) ? 1 : 0;
            SkillType payoffType = payoffType(build);
            NpcRole role = build.roleId() == null ? null : NpcRoles.byId(build.roleId());
            namedPayoffs += payoffType != null && role != null && role.isPayoff(payoffType.getId()) ? 1 : 0;
            payoffsOffIdentity += payoffType != null && offIdentity(identity, payoffType) ? 1 : 0;
            buildsByIdentity.merge(identity.describe(), 1, Integer::sum);
            boolean targetingCore = false;
            boolean safetyOverridesNode = AllocatedNode.of(build.shipData()).stream()
                    .anyMatch(allocated -> SAFETY_OVERRIDES.equals(allocated.effectiveType().getId()));
            List<AllocatedNode> charged = chargedNodes(build);
            Set<String> convertedNodeIds = nodeIdsAllocatedBy(build, NpcBuildStep.CONVERTED_HULLMOD);
            countIdentityAxes(build, identity, charged);
            for (AllocatedNode allocated : charged) {
                SkillType type = allocated.effectiveType();
                chargedNodes++;
                identityNodes += onIdentity(identity, type) ? 1 : 0;
                if (NpcGoalTier.isGoal(allocated.node().getType().getTier())) {
                    boolean picked = !convertedNodeIds.contains(allocated.node().getId());
                    goalsOffIdentity += picked && offIdentity(identity, type) ? 1 : 0;
                } else {
                    travelNodes++;
                    affinityNodes += isAffinityNode(type) ? 1 : 0;
                }
                targetingCore |= TARGETING_CORES.contains(type.getId());
            }
            allocatedSafetyOverrides += safetyOverridesNode ? 1 : 0;
            if (identity.safetyOverrides()) {
                safetyOverridesBuilds++;
                safetyOverridesWithTargetingCore += targetingCore ? 1 : 0;
            } else {
                otherBuilds++;
                otherWithTargetingCore += targetingCore ? 1 : 0;
            }
            if (targetingCoreRuleApplies(identity)) {
                gunBuilds++;
                gunBuildsWithTargetingCore += targetingCore ? 1 : 0;
            }
        }

        private static boolean targetingCoreRuleApplies(NpcBuildIdentity identity) {
            return !identity.safetyOverrides() && identity.frame() != NpcBuildIdentity.Frame.PURE_CARRIER
                    && !identity.layers().contains(NpcDefenceLayer.PHASE);
        }

        private void countIdentityAxes(NpcTreeBuild build, NpcBuildIdentity identity, List<AllocatedNode> charged) {
            Set<String> convertedNodeIds = nodeIdsAllocatedBy(build, NpcBuildStep.CONVERTED_HULLMOD, NpcBuildStep.PATH_TO_CONVERTED_HULLMOD);
            Map<NpcWeaponFamily, Integer> nodesByFocusFamily = new EnumMap<>(NpcWeaponFamily.class);
            for (AllocatedNode allocated : charged) {
                SkillType type = allocated.effectiveType();
                conversionNodes += convertedNodeIds.contains(allocated.node().getId()) ? 1 : 0;
                supplementNodes += identity.familyFit(type) == NpcBuildIdentity.FamilyFit.SUPPLEMENT ? 1 : 0;
                layerNodes += identity.layersServedBy(type).isEmpty() ? 0 : 1;
                identity.focusFamiliesServedBy(type).forEach(family -> nodesByFocusFamily.merge(family, 1, Integer::sum));
            }
            Map<NpcWeaponFamily, Float> focusShares = identity.focusShares();
            float leastShare = Float.NaN;
            for (NpcWeaponFamily family : focusShares.keySet()) {
                float share = nodesByFocusFamily.getOrDefault(family, 0) / (float) Math.max(1, charged.size());
                leastShare = Float.isNaN(leastShare) ? share : Math.min(leastShare, share);
            }
            if (!Float.isNaN(leastShare)) {
                focusBuilds++;
                leastFocusShare += leastShare;
                focusMinimumShare += focusShares.values().stream().min(Float::compare).orElse(0f);
            }
        }

        String focusColumn() {
            return focusBuilds == 0 ? "-" : Math.round(100f * leastFocusShare / focusBuilds) + "/" + Math.round(100f * focusMinimumShare / focusBuilds);
        }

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
            gunBuilds += other.gunBuilds;
            gunBuildsWithTargetingCore += other.gunBuildsWithTargetingCore;
            namedPayoffs += other.namedPayoffs;
            payoffsOffIdentity += other.payoffsOffIdentity;
            allocatedSafetyOverrides += other.allocatedSafetyOverrides;
            conversionNodes += other.conversionNodes;
            supplementNodes += other.supplementNodes;
            layerNodes += other.layerNodes;
            focusBuilds += other.focusBuilds;
            leastFocusShare += other.leastFocusShare;
            focusMinimumShare += other.focusMinimumShare;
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
            return String.format("%-30s %3d  %5s  %6s  %5s  %5s  %5s  %5.2f  %5s  %5s  %5s  %5s  %7s  %5s  %5s  %5s  %5s  %5s  %5s  %s", label, nodeCount,
                    percent(identityNodes, chargedNodes), focusColumn(), percent(layerNodes, chargedNodes), percent(supplementNodes, chargedNodes),
                    percent(conversionNodes, chargedNodes), goalsOffIdentity / (float) Math.max(1, builds), percent(affinityNodes, travelNodes),
                    percent(gunBuildsWithTargetingCore, gunBuilds), percent(otherWithTargetingCore, otherBuilds),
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
        List<String> lines = new ArrayList<>(IDENTITY_LEGEND);
        Map<String, NpcFluxReport.Measure> fluxByArchetype = fluxMeasures(NpcBuildQuality.FACTION);
        lines.add(String.format("%-30s %3s  %5s  %6s  %5s  %5s  %5s  %5s  %5s  %5s  %5s  %5s  %7s  %5s  %5s  %5s  %5s  %5s  %5s  %s", "archetype", "n", "ident",
                "focus", "layer", "supp", "conv", "offG", "affin", "tc", "tcAll", "so", "so tc", "payof", "named", "offPf", "fluxB", "fluxA", "mount", "identities"));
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

    @Test
    void reportsWhichFittedWeaponsCountAsSupplementsAndTheGapEachFills() throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("Fitted weapons outside the main focus at " + NODE_COUNT + " nodes, " + REPORT_BUILDS_PER_CELL + " builds per row: the supplements "
                + "(weapons for the job gap they fill, in how many builds), the strays that fill no gap (at low quality, every off-focus weapon scoring high on an axis counts), and supplement nodes' share of charged nodes "
                + "(cap " + Math.round(100f * NpcSupplements.SHARE_CAP) + "%)");
        List<String> problems = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            for (NpcBuildQuality quality : NpcBuildQuality.values()) {
                Map<String, Integer> buildsBySupplement = new TreeMap<>();
                Set<String> supplementWeaponIds = new TreeSet<>();
                int chargedNodes = 0;
                int supplementNodes = 0;
                String focus = "";
                Set<String> offFocusWeaponIds = new TreeSet<>();
                for (int buildIndex = 0; buildIndex < REPORT_BUILDS_PER_CELL; buildIndex++) {
                    long seed = archetype.name().hashCode() * 131L + NODE_COUNT * 17L + buildIndex;
                    NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(NODE_COUNT).build(), quality)
                            .withPersonality(PERSONALITIES.get(buildIndex % PERSONALITIES.size()));
                    NpcTreeBuild build = NpcSkillTreeBuilder.generate(request, new Random(seed));
                    NpcBuildIdentity identity = identityOf(archetype, build, seed);
                    focus = String.join("+", identity.focusFamilies().stream().map(NpcWeaponFamily::tag).toList());
                    for (NpcSupplements.Supplement supplement : identity.supplements().supplements()) {
                        buildsBySupplement.merge(String.join("+", supplement.weaponIds()) + " for " + String.join("+", supplement.roles()), 1, Integer::sum);
                        supplementWeaponIds.addAll(supplement.weaponIds());
                    }
                    for (String weaponId : archetype.weaponIds()) {
                        NpcWeaponFamily family = NpcWeaponProfiles.familyOf(weaponId);
                        if (family != null && !identity.focusFamilies().contains(family)) {
                            offFocusWeaponIds.add(weaponId);
                        }
                    }
                    for (AllocatedNode allocated : chargedNodes(build)) {
                        chargedNodes++;
                        supplementNodes += identity.familyFit(allocated.effectiveType()) == NpcBuildIdentity.FamilyFit.SUPPLEMENT ? 1 : 0;
                    }
                }
                Set<String> strays = new TreeSet<>(offFocusWeaponIds);
                strays.removeAll(supplementWeaponIds);
                StringJoiner supplements = new StringJoiner("; ");
                buildsBySupplement.forEach((supplement, builds) -> supplements.add(supplement + " " + builds + "/" + REPORT_BUILDS_PER_CELL));
                lines.add(String.format("%-30s %-8s focus %-22s supp nodes %4s | %s | strays: %s", archetype.name(), quality.name(), focus,
                        IdentityTally.percent(supplementNodes, chargedNodes), supplements.length() == 0 ? "none" : supplements,
                        strays.isEmpty() ? "none" : String.join(", ", strays)));
                Set<String> strongStrays = new TreeSet<>(strays);
                strongStrays.removeIf(weaponId -> NpcJobGap.strongAxesOf(NpcWeaponProfiles.of(weaponId)).isEmpty());
                if (quality == NpcBuildQuality.LOW && !strongStrays.isEmpty()) {
                    problems.add(archetype.name() + " at low quality left " + strongStrays + " out of its supplements, though they score high on an axis");
                }
            }
        }
        Files.createDirectories(SUPPLEMENT_REPORT_FILE.getParent());
        Files.write(SUPPLEMENT_REPORT_FILE, lines, StandardCharsets.UTF_8);
        lines.forEach(System.out::println);

        assertEquals(List.of(), problems);
    }

    @Test
    void reportsFluxBalanceBeforeAndAfterPerArchetypeAndBuildQuality() throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("Stock variant weapon flux over dissipation before and after flux balance (line job), the band it balances to, mount weight left "
                + "fitted, and the weapons it downsized (a>b) or emptied (a>empty)");
        lines.add(String.format("%-30s %-8s %5s  %5s  %5s  %4s  %5s  %s", "archetype", "quality", "band", "fluxB", "fluxA", "in", "mount", "changed"));
        List<String> outsideBand = new ArrayList<>();
        for (NpcBuildQuality quality : NpcBuildQuality.values()) {
            Map<String, NpcFluxReport.Measure> fluxByArchetype = fluxMeasures(quality);
            for (Archetype archetype : NpcArchetypes.ALL) {
                NpcFluxReport.Measure measure = fluxByArchetype.get(archetype.name());
                if (measure == null) {
                    continue;
                }
                boolean balances = Float.isFinite(measure.bandLimit());
                lines.add(String.format("%-30s %-8s %5s  %5.2f  %5.2f  %4s  %4d%%  %s", archetype.name(), quality.name(),
                        balances ? String.format("%.2f", measure.bandLimit()) : "none", measure.fluxBefore(), measure.fluxAfter(),
                        measure.insideBand() ? "yes" : "no", Math.round(100f * measure.mountWeightLeft()), String.join(", ", measure.changedWeapons())));
                if (!measure.insideBand()) {
                    outsideBand.add(archetype.name() + " " + quality);
                }
            }
            lines.add("");
        }
        Files.createDirectories(FLUX_REPORT_FILE.getParent());
        Files.write(FLUX_REPORT_FILE, lines, StandardCharsets.UTF_8);
        lines.forEach(System.out::println);

        assertEquals(List.of(), outsideBand);
    }

    private static Set<String> nodeIdsAllocatedBy(NpcTreeBuild build, String... outcomePrefixes) {
        Set<String> nodeIds = new HashSet<>();
        for (NpcBuildStep step : build.steps()) {
            for (String outcomePrefix : outcomePrefixes) {
                if (step.outcome().startsWith(outcomePrefix)) {
                    nodeIds.add(step.nodeId());
                }
            }
        }
        return nodeIds;
    }

    private static Map<String, NpcFluxReport.Measure> fluxMeasures(NpcBuildQuality quality) throws IOException {
        Map<String, NpcFluxReport.Measure> fluxByArchetype = new HashMap<>();
        if (!VanillaWeaponData.available()) {
            return fluxByArchetype;
        }
        try (TestGame game = TestGame.open()) {
            NpcFluxReport fluxReport = NpcFluxReport.load(game);
            for (Archetype archetype : NpcArchetypes.ALL) {
                NpcFluxReport.Measure measure = fluxReport.measure(archetype.variantId(),
                        NpcBuildIdentity.focusOf(archetype.weaponShare(), archetype.hullFrame()), archetype.profile().phaseHull(), quality);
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
        IdentityTally tally = new IdentityTally();
        for (int buildIndex = 0; buildIndex < REPORT_BUILDS_PER_CELL; buildIndex++) {
            String personality = PERSONALITIES.get(buildIndex % PERSONALITIES.size());
            long seed = archetype.name().hashCode() * 131L + nodeCount * 17L + buildIndex;
            NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(nodeCount).build()).withPersonality(personality);
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(request, new Random(seed));
            NpcBuildIdentity identity = identityOf(archetype, build, seed);
            tally.count(build, identity);
        }
        return tally;
    }

    private static final class QualityTally {

        private int builds;
        private int payoffsReached;
        private int chargedNodes;
        private int identityNodes;
        private int offFocusNodes;
        private int goals;
        private int goalsOffIdentity;
        private float goalPower;
        private int buildDefiningGoals;
        private int utilityGoals;
        private int offFocusPicks;
        private int nodesWanted;
        private final IdentityTally axes = new IdentityTally();

        void count(Archetype archetype, NpcTreeBuild build, long seed, int nodeCount) {
            NpcBuildIdentity identity = identityOf(archetype, build, seed);
            Set<String> chosenGoalIds = pickedNodeIds(build, NpcBuildStep.GOAL, NpcBuildStep.PAYOFF);
            List<AllocatedNode> charged = chargedNodes(build);
            Set<String> convertedNodeIds = nodeIdsAllocatedBy(build, NpcBuildStep.CONVERTED_HULLMOD);
            axes.count(build, identity);
            builds++;
            nodesWanted += nodeCount;
            payoffsReached += reachedPayoff(build) ? 1 : 0;
            offFocusPicks += offFocusPicks(build, identity, charged);
            for (AllocatedNode allocated : charged) {
                SkillType type = allocated.effectiveType();
                chargedNodes++;
                identityNodes += onIdentity(identity, type) ? 1 : 0;
                offFocusNodes += identity.familyFit(type) == NpcBuildIdentity.FamilyFit.OFF_FOCUS ? 1 : 0;
                if (NpcGoalTier.isGoal(allocated.node().getType().getTier()) && !convertedNodeIds.contains(allocated.node().getId())) {
                    goalsOffIdentity += offIdentity(identity, type) ? 1 : 0;
                }
                if (chosenGoalIds.contains(allocated.node().getId())) {
                    float power = NpcNodeTags.powerOf(type);
                    goals++;
                    goalPower += power;
                    buildDefiningGoals += power >= BUILD_DEFINING_POWER ? 1 : 0;
                    utilityGoals += power <= UTILITY_POWER ? 1 : 0;
                }
            }
        }

        private static int offFocusPicks(NpcTreeBuild build, NpcBuildIdentity identity, List<AllocatedNode> charged) {
            Map<String, SkillType> chargedTypeByNodeId = new HashMap<>();
            charged.forEach(allocated -> chargedTypeByNodeId.put(allocated.node().getId(), allocated.effectiveType()));
            Set<String> pickedNodeIds = pickedNodeIds(build, NpcBuildStep.GOAL, NpcBuildStep.PAYOFF, NpcBuildStep.ALLOCATED);
            float supplementShareCap = identity.supplements().shareCap();
            int chargedSoFar = 0;
            int supplementsSoFar = 0;
            int picks = 0;
            for (NpcBuildStep step : build.steps()) {
                SkillType type = step.outcome().startsWith(NpcBuildStep.ALLOCATED) ? chargedTypeByNodeId.get(step.nodeId()) : null;
                if (type == null) {
                    continue;
                }
                NpcBuildIdentity.FamilyFit familyFit = identity.familyFit(type);
                boolean supplement = familyFit == NpcBuildIdentity.FamilyFit.SUPPLEMENT;
                boolean beyondSupplementRoom = supplement && supplementsSoFar + 1 > (int) Math.floor(supplementShareCap * (chargedSoFar + 1));
                if (pickedNodeIds.contains(step.nodeId()) && (familyFit == NpcBuildIdentity.FamilyFit.OFF_FOCUS || beyondSupplementRoom)) {
                    picks++;
                }
                chargedSoFar++;
                supplementsSoFar += supplement ? 1 : 0;
            }
            return picks;
        }

        private static Set<String> pickedNodeIds(NpcTreeBuild build, String... outcomes) {
            Set<String> pickedNodeIds = new HashSet<>();
            for (NpcBuildStep step : build.steps()) {
                for (String outcome : outcomes) {
                    if (step.outcome().equals(outcome) || step.outcome().equals(outcome + NpcBuildStep.FREED_OP_SUFFIX)) {
                        pickedNodeIds.add(step.nodeId());
                    }
                }
            }
            return pickedNodeIds;
        }

        void add(QualityTally other) {
            builds += other.builds;
            payoffsReached += other.payoffsReached;
            chargedNodes += other.chargedNodes;
            identityNodes += other.identityNodes;
            offFocusNodes += other.offFocusNodes;
            goals += other.goals;
            goalsOffIdentity += other.goalsOffIdentity;
            goalPower += other.goalPower;
            buildDefiningGoals += other.buildDefiningGoals;
            utilityGoals += other.utilityGoals;
            offFocusPicks += other.offFocusPicks;
            nodesWanted += other.nodesWanted;
            axes.add(other.axes);
        }

        float averageGoalPower() {
            return goals == 0 ? 0f : goalPower / goals;
        }

        float identityShare() {
            return chargedNodes == 0 ? 0f : identityNodes / (float) chargedNodes;
        }

        float offFocusShare() {
            return chargedNodes == 0 ? 0f : offFocusNodes / (float) chargedNodes;
        }

        String row(String label, String nodeCount) {
            return String.format("%-8s %4s  %5s  %5s  %6s  %5s  %5s  %5s  %5s  %5s  %5.2f  %5.2f  %5.2f  %5s  %5s  %5s", label, nodeCount,
                    IdentityTally.percent(chargedNodes, nodesWanted), IdentityTally.percent(identityNodes, chargedNodes), axes.focusColumn(),
                    IdentityTally.percent(axes.layerNodes, axes.chargedNodes), IdentityTally.percent(axes.supplementNodes, axes.chargedNodes),
                    IdentityTally.percent(offFocusNodes, chargedNodes), IdentityTally.percent(axes.affinityNodes, axes.travelNodes),
                    IdentityTally.percent(axes.gunBuildsWithTargetingCore, axes.gunBuilds), goals / (float) Math.max(1, builds),
                    goalsOffIdentity / (float) Math.max(1, builds), averageGoalPower(), IdentityTally.percent(buildDefiningGoals, goals),
                    IdentityTally.percent(utilityGoals, goals), IdentityTally.percent(payoffsReached, builds));
        }
    }

    @Test
    void reportsIdentityOffIdentityGoalsAndGoalPowerPerBuildQuality() throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("Per build quality, " + QUALITY_BUILDS_PER_CELL + " builds per archetype and node count. spent: charged nodes over nodes wanted "
                + "(freed hull mod OP adds nodes). ident/focus/layer/supp/affin/tc as in the cohesion report. offF: off-focus nodes' share of charged "
                + "nodes. goals and offG: goals and off-identity goals per build. power: chosen goals' average power, p1.6 and p0.6 the share "
                + "build-defining and utility.");
        lines.add(String.format("%-8s %4s  %5s  %5s  %6s  %5s  %5s  %5s  %5s  %5s  %5s  %5s  %5s  %5s  %5s  %5s", "quality", "n", "spent", "ident",
                "focus", "layer", "supp", "offF", "affin", "tc", "goals", "offG", "power", "p1.6", "p0.6", "payof"));
        Map<NpcBuildQuality, QualityTally> totalByQuality = new EnumMap<>(NpcBuildQuality.class);
        for (NpcBuildQuality quality : NpcBuildQuality.values()) {
            QualityTally qualityTotal = new QualityTally();
            for (int nodeCount : REPORT_NODE_COUNTS) {
                QualityTally tally = new QualityTally();
                for (Archetype archetype : NpcArchetypes.ALL) {
                    for (int buildIndex = 0; buildIndex < QUALITY_BUILDS_PER_CELL; buildIndex++) {
                        long seed = archetype.name().hashCode() * 131L + nodeCount * 17L + buildIndex;
                        NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(nodeCount).build(), quality)
                                .withPersonality(PERSONALITIES.get(buildIndex % PERSONALITIES.size()));
                        tally.count(archetype, NpcSkillTreeBuilder.generate(request, new Random(seed)), seed, nodeCount);
                    }
                }
                lines.add(tally.row(quality.name(), String.valueOf(nodeCount)));
                qualityTotal.add(tally);
            }
            lines.add(qualityTotal.row(quality.name(), "all"));
            lines.add("");
            totalByQuality.put(quality, qualityTotal);
        }
        lines.add(String.format("%-8s %8s  %5s  %5s  %5s", "grants", "notables", "power", "p1.6", "p0.6"));
        for (NpcBuildQuality quality : NpcBuildQuality.values()) {
            lines.add(grantPowerRow(quality));
        }
        Files.createDirectories(QUALITY_REPORT_FILE.getParent());
        Files.write(QUALITY_REPORT_FILE, lines, StandardCharsets.UTF_8);
        lines.forEach(System.out::println);

        QualityTally low = totalByQuality.get(NpcBuildQuality.LOW);
        QualityTally elite = totalByQuality.get(NpcBuildQuality.ELITE);
        assertEquals(0, elite.offFocusPicks, "off-focus or over-room supplement goals and fillers in elite builds");
        assertTrue(elite.averageGoalPower() >= low.averageGoalPower(), "elite goal power " + elite.averageGoalPower() + ", low " + low.averageGoalPower());
    }

    private static String grantPowerRow(NpcBuildQuality quality) {
        int notables = 0;
        float power = 0f;
        int buildDefining = 0;
        int utility = 0;
        for (String volume : SkillTags.FACTION_VOLUMES) {
            for (Archetype archetype : NpcArchetypes.ALL) {
                NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(NODE_COUNT).build(), quality);
                NpcVolumeGrants.Picks picks = NpcVolumeGrants.pick(volume, request, VOLUME_GRANT_LEVEL_SHARE, new Random((volume + archetype.name()).hashCode()));
                for (NpcVolumeGrants.Grant grant : picks.notables()) {
                    float grantPower = NpcNodeTags.powerOf(SkillTree.get(grant.nodeId()).getType());
                    notables++;
                    power += grantPower;
                    buildDefining += grantPower >= BUILD_DEFINING_POWER ? 1 : 0;
                    utility += grantPower <= UTILITY_POWER ? 1 : 0;
                }
            }
        }
        return String.format("%-8s %8d  %5.2f  %5s  %5s", quality.name(), notables, notables == 0 ? 0f : power / notables,
                IdentityTally.percent(buildDefining, notables), IdentityTally.percent(utility, notables));
    }

    @Test
    void reportsHowManyFleetsFailEachAuditCheckBeforeAndAfterRepair() throws IOException, JSONException {
        NpcFleetAuditReport.Result report = NpcFleetAuditReport.report();
        Files.createDirectories(FLEET_AUDIT_REPORT_FILE.getParent());
        Files.writeString(FLEET_AUDIT_REPORT_FILE, report.text(), StandardCharsets.UTF_8);
        System.out.println(report.text());

        assertTrue(Files.exists(FLEET_AUDIT_REPORT_FILE));
        assertEquals(0, report.keptRepairsWithoutImprovement(), report.text());
        assertEquals(0, report.checksBrokenByRepairs(), report.text());
    }

    @Test
    void reportsTheVolumeGrantsEachFactionGivesEachArchetypeAndWhichLoadoutFactChoseThem() throws IOException {
        List<String> lines = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        for (String volume : SkillTags.FACTION_VOLUMES) {
            lines.add(volume);
            for (Archetype archetype : NpcArchetypes.ALL) {
                NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(NODE_COUNT).build());
                long seed = (volume + archetype.name()).hashCode();
                NpcVolumeGrants.Picks picks = NpcVolumeGrants.pick(volume, request, VOLUME_GRANT_LEVEL_SHARE, new Random(seed));
                NpcTreeBuild build = NpcSkillTreeBuilder.generate(request.withMoreGrants(picks.nodeIds()), new Random(seed));
                StringJoiner notables = new StringJoiner("; ");
                picks.notables().forEach(grant -> notables.add(grant.nodeId() + " (" + grant.reason() + ")"));
                StringJoiner smallNodes = new StringJoiner(", ");
                picks.smallNodes().forEach(grant -> smallNodes.add(grant.nodeId()));
                lines.add(String.format("  %-30s %s | %s | tree fed: %s", archetype.name(), notables, smallNodes, fedByGrants(build, picks)));
                NpcVolumeGrants.Offer offer = NpcVolumeGrants.offerFor(request.buildQuality(), VOLUME_GRANT_LEVEL_SHARE);
                List<String> placed = picks.keptIn(build.shipData()::isFleetGranted);
                if (placed.size() != picks.nodeIds().size()) {
                    problems.add(volume + " / " + archetype.name() + " placed only " + placed + " of " + picks.nodeIds());
                }
                if (picks.notables().size() > offer.notables() || picks.smallNodes().size() > offer.smallNodes()) {
                    problems.add(volume + " / " + archetype.name() + " was granted more than its offer: " + picks);
                }
                for (String nodeId : picks.nodeIds()) {
                    if (!volume.equals(SkillTree.get(nodeId).getVolume())) {
                        problems.add(volume + " / " + archetype.name() + " was granted " + nodeId + " from another volume");
                    }
                }
            }
            lines.add("");
        }
        lines.addAll(volumeGrantSummary());
        Files.createDirectories(VOLUME_GRANT_REPORT_FILE.getParent());
        Files.write(VOLUME_GRANT_REPORT_FILE, lines, StandardCharsets.UTF_8);
        lines.forEach(System.out::println);

        assertEquals(List.of(), problems);
    }

    private static List<String> volumeGrantSummary() {
        List<String> lines = new ArrayList<>();
        lines.add("Per volume and build quality over every archetype at the level cap: notables and small nodes granted per ship against the offer, "
                + "ships granted no notable, and the share of granted notables no loadout fact chose (general)");
        lines.add(String.format("%-16s %-8s %7s  %9s  %6s  %7s", "volume", "quality", "offer", "per ship", "none", "general"));
        for (String volume : SkillTags.FACTION_VOLUMES) {
            for (NpcBuildQuality quality : NpcBuildQuality.values()) {
                int ships = 0;
                int notables = 0;
                int smallNodes = 0;
                int shipsWithoutNotables = 0;
                int generalNotables = 0;
                for (Archetype archetype : NpcArchetypes.ALL) {
                    NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(NODE_COUNT).build(), quality);
                    NpcVolumeGrants.Picks picks = NpcVolumeGrants.pick(volume, request, VOLUME_GRANT_LEVEL_SHARE,
                            new Random((volume + archetype.name()).hashCode()));
                    ships++;
                    notables += picks.notables().size();
                    smallNodes += picks.smallNodes().size();
                    shipsWithoutNotables += picks.notables().isEmpty() ? 1 : 0;
                    generalNotables += (int) picks.notables().stream().filter(grant -> chosenByNoLoadoutFact(grant.reason())).count();
                }
                NpcVolumeGrants.Offer offer = NpcVolumeGrants.offerFor(quality, VOLUME_GRANT_LEVEL_SHARE);
                lines.add(String.format("%-16s %-8s %3d+%-3d  %4.1f+%-4.1f  %6s  %7s", volume, quality.name(), offer.notables(), offer.smallNodes(),
                        notables / (float) ships, smallNodes / (float) ships, IdentityTally.percent(shipsWithoutNotables, ships),
                        IdentityTally.percent(generalNotables, notables)));
            }
        }
        lines.add("");
        return lines;
    }

    private static boolean chosenByNoLoadoutFact(String reason) {
        Set<String> reasons = new HashSet<>(List.of(reason.split(", ")));
        reasons.remove(FIRST_GRANT_REASON);
        return reasons.equals(Set.of(GENERAL_GRANT_REASON));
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

    private static String fedByGrants(NpcTreeBuild build, NpcVolumeGrants.Picks picks) {
        Set<String> fedTypeIds = new TreeSet<>();
        for (String grantedNodeId : picks.nodeIds()) {
            fedTypeIds.addAll(NpcSynergies.fedBy(SkillTree.get(grantedNodeId).getType().getId()).keySet());
        }
        StringJoiner fed = new StringJoiner(", ");
        for (AllocatedNode allocated : chargedNodes(build)) {
            if (fedTypeIds.contains(allocated.effectiveType().getId())) {
                fed.add(allocated.node().getId());
            }
        }
        return fed.length() == 0 ? "-" : fed.toString();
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
