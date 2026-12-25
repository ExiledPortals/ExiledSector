package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.build.NpcArchetypes.Archetype;
import exiledsector.skills.npc.elite.NpcAuraReservation;
import exiledsector.skills.npc.elite.NpcCriticalStrikeNodes;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcEliteModifierReportTest {

    private static final String RUN_PROPERTY = "exiledsector.npcReports";
    private static final Path REPORT_FILE = Path.of("target", "npc-elite-modifier-report.txt");
    private static final int BUILDS_PER_CELL = 12;
    private static final int NODE_COUNT = 40;
    private static final List<Integer> REPORT_NODE_COUNTS = List.of(15, 25, 40, 60);
    private static final float GRANTED_CAP_PERCENT = 35f;
    private static final Map<Integer, List<String>> AURAS_BY_COUNT = Map.of(
            1, List.of(TestEliteAuras.DISCIPLINE),
            2, List.of(TestEliteAuras.NETWORKED_FIRE_CONTROL, TestEliteAuras.CLARITY),
            3, List.of(TestEliteAuras.NETWORKED_FIRE_CONTROL, TestEliteAuras.PRISMATIC_CASCADE_EMITTER, TestEliteAuras.COHESION_FIELD_EMITTER));
    private static final Map<Integer, Float> MAX_AVERAGE_RESERVED_AFTER_TREE = Map.of(1, 16.5f, 2, 23f, 3, 20f);
    private static final Set<NpcWeaponFamily> EVERY_FAMILY = EnumSet.allOf(NpcWeaponFamily.class);
    private static final List<String> AURA_ARCHETYPES = List.of("destroyer_lowtech", "cruiser_midline", "cruiser_hightech", "cruiser_missile",
            "capital_battleship", "capital_battlecarrier", "capital_bays_gunship");
    private static final List<String> CRITICAL_STRIKE_ARCHETYPES = List.of("frigate_ballistic", "frigate_energy_shielded", "destroyer_lowtech",
            "cruiser_midline", "cruiser_hightech", "cruiser_missile", "cruiser_phase", "capital_battleship", "capital_bays_gunship");

    @BeforeAll
    static void loadRealData() throws Exception {
        assumeTrue(Boolean.getBoolean(RUN_PROPERTY), "runs only with -D" + RUN_PROPERTY + "=true");
        RealSkillData.load();
        NpcCohesionData.load();
        TestEliteAuras.register();
    }

    private record AuraTally(int builds, float granted, float reservedAfter, int reservationNodes, int treeAuras, List<String> problems) {
    }

    private record CriticalStrikeTally(int builds, float criticalStrikeChance, int chargedNodes, int criticalStrikeNodes, int criticalStrikePayoffs) {

        float criticalStrikeShare() {
            return chargedNodes == 0 ? 0f : criticalStrikeNodes / (float) chargedNodes;
        }
    }

    @Test
    void auraShipsEndNearTheReservationTargetAndCriticalStrikeShipsLeanOnCriticalStrikes() throws IOException {
        List<String> lines = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        lines.add("Aura ships: flux capacity their granted auras reserve before the tree (granted) and after it (after, averaged over "
                + BUILDS_PER_CELL + " builds), flux reservation nodes and tree auras taken per build. Target after the tree: "
                + NpcAuraReservation.THRESHOLD_PERCENT + "%. Critical strike ships: total critical strike chance, charged nodes on critical "
                + "strikes and builds whose payoff is a critical strike node, against the same ship without the modifier (base).");
        lines.add(String.format("%-26s %3s  %6s  %8s  %8s  %8s  %8s", "aura ship", "n", "auras", "granted", "after", "resNodes", "treeAura"));
        for (int nodeCount : REPORT_NODE_COUNTS) {
            for (int auraCount = 1; auraCount <= AURAS_BY_COUNT.size(); auraCount++) {
                List<String> auras = AURAS_BY_COUNT.get(auraCount);
                for (String archetypeName : AURA_ARCHETYPES) {
                    AuraTally tally = auraTally(NpcArchetypes.named(archetypeName), auras, nodeCount);
                    problems.addAll(tally.problems());
                    if (tally.granted() > GRANTED_CAP_PERCENT) {
                        problems.add(archetypeName + " with " + auras + " is granted " + tally.granted() + "%, over the cap");
                    }
                    if (nodeCount == NODE_COUNT && tally.reservedAfter() > MAX_AVERAGE_RESERVED_AFTER_TREE.get(auraCount)) {
                        problems.add(archetypeName + " with " + auras + " still reserves " + tally.reservedAfter() + "% on average after its tree");
                    }
                    lines.add(String.format("%-26s %3d  %6d  %7.1f%%  %7.1f%%  %8.2f  %8.2f", archetypeName, nodeCount, auraCount, tally.granted(),
                            tally.reservedAfter(), tally.reservationNodes() / (float) tally.builds(), tally.treeAuras() / (float) tally.builds()));
                }
                lines.add("");
            }
        }
        lines.add(String.format("%-26s %3s  %8s  %8s  %8s  %8s  %8s  %8s", "critical strike ship", "n", "chance", "base", "crit%", "base%", "payoff",
                "base"));
        for (int nodeCount : REPORT_NODE_COUNTS) {
            for (String archetypeName : CRITICAL_STRIKE_ARCHETYPES) {
                Archetype archetype = NpcArchetypes.named(archetypeName);
                CriticalStrikeTally elite = criticalStrikeTally(archetype, true, nodeCount);
                CriticalStrikeTally base = criticalStrikeTally(archetype, false, nodeCount);
                if (nodeCount == NODE_COUNT && elite.criticalStrikePayoffs() == 0) {
                    problems.add(archetypeName + " never took a critical strike payoff");
                }
                if (nodeCount == NODE_COUNT && elite.criticalStrikeShare() <= base.criticalStrikeShare()) {
                    problems.add(archetypeName + " put " + elite.criticalStrikeShare() + " of its nodes on critical strikes, the baseline "
                            + base.criticalStrikeShare());
                }
                lines.add(String.format("%-26s %3d  %7.1f%%  %7.1f%%  %7s  %7s  %8s  %8s", archetypeName, nodeCount, elite.criticalStrikeChance(),
                        base.criticalStrikeChance(), percent(elite.criticalStrikeNodes(), elite.chargedNodes()),
                        percent(base.criticalStrikeNodes(), base.chargedNodes()), elite.criticalStrikePayoffs() + "/" + elite.builds(),
                        base.criticalStrikePayoffs() + "/" + base.builds()));
            }
            lines.add("");
        }
        Files.createDirectories(REPORT_FILE.getParent());
        Files.write(REPORT_FILE, lines, StandardCharsets.UTF_8);
        lines.forEach(System.out::println);

        assertEquals(List.of(), problems);
    }

    private static AuraTally auraTally(Archetype archetype, List<String> auras, int nodeCount) {
        HullSize hullSize = archetype.profile().hullSize();
        float granted = NpcAuraReservation.reservedPercent(auras, List.of(), hullSize);
        float reservedAfter = 0f;
        int reservationNodes = 0;
        int treeAuras = 0;
        List<String> problems = new ArrayList<>();
        for (int buildIndex = 0; buildIndex < BUILDS_PER_CELL; buildIndex++) {
            String label = archetype.name() + " with " + auras + " #" + buildIndex + (nodeCount == NODE_COUNT ? "" : " at " + nodeCount);
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.surveyed(archetype.requestWithHullMods(nodeCount).build())
                    .withEliteModifiers(new NpcEliteModifiers(auras, false)), new Random(label.hashCode()));
            List<SkillType> treeTypes = AllocatedNode.of(build.shipData()).stream().map(AllocatedNode::effectiveType).toList();
            float reserved = NpcAuraReservation.reservedPercent(auras, treeTypes, hullSize);
            reservedAfter += reserved;
            reservationNodes += (int) build.steps().stream().filter(step -> step.outcome().startsWith(NpcBuildStep.FLUX_RESERVATION)).count();
            boolean treeAura = treeTypes.stream().anyMatch(NpcAuraReservation::carriesReservingAura);
            treeAuras += treeAura ? 1 : 0;
            if (treeAura && NpcAuraReservation.overThreshold(reserved)) {
                problems.add(label + " took a tree aura its reservation cannot carry: " + reserved + "%");
            }
            if (treeTypes.stream().anyMatch(NpcSafetyOverrides::isSafetyOverrides)) {
                problems.add(label + " took Safety Overrides");
            }
            if (reservationComesAfterPayoff(build)) {
                problems.add(label + " took flux reservation after its payoff");
            }
        }
        return new AuraTally(BUILDS_PER_CELL, granted, reservedAfter / BUILDS_PER_CELL, reservationNodes, treeAuras, problems);
    }

    private static boolean reservationComesAfterPayoff(NpcTreeBuild build) {
        boolean payoffTaken = false;
        for (NpcBuildStep step : build.steps()) {
            payoffTaken |= step.outcome().startsWith(NpcBuildStep.PAYOFF);
            if (payoffTaken && step.outcome().startsWith(NpcBuildStep.FLUX_RESERVATION)) {
                return true;
            }
        }
        return false;
    }

    private static CriticalStrikeTally criticalStrikeTally(Archetype archetype, boolean criticalStrikeShip, int nodeCount) {
        float criticalStrikeChance = 0f;
        int chargedNodes = 0;
        int criticalStrikeNodes = 0;
        int criticalStrikePayoffs = 0;
        HullSize hullSize = archetype.profile().hullSize();
        for (int buildIndex = 0; buildIndex < BUILDS_PER_CELL; buildIndex++) {
            NpcBuildRequest request = archetype.surveyed(archetype.requestWithHullMods(nodeCount).build());
            if (criticalStrikeShip) {
                request = request.withEliteModifiers(new NpcEliteModifiers(List.of(), true));
            }
            String seedLabel = archetype.name() + "#" + buildIndex + (nodeCount == NODE_COUNT ? "" : " at " + nodeCount);
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(request, new Random(seedLabel.hashCode()));
            float flatChance = criticalStrikeShip ? NpcEliteShips.CRITICAL_STRIKE_CHANCE : 0f;
            float increasedChance = 0f;
            for (AllocatedNode allocated : AllocatedNode.of(build.shipData())) {
                SkillType type = allocated.effectiveType();
                for (SkillTypeEffect typeEffect : type.effectsFor(hullSize)) {
                    if (typeEffect.effect() == WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT) {
                        flatChance += typeEffect.magnitude();
                    } else if (typeEffect.effect() == WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_PERCENT) {
                        increasedChance += typeEffect.magnitude();
                    }
                }
                if (isCharged(build, allocated)) {
                    chargedNodes++;
                    criticalStrikeNodes += onCriticalStrikes(type) ? 1 : 0;
                }
            }
            criticalStrikeChance += flatChance * (1f + increasedChance / 100f);
            criticalStrikePayoffs += payoffOnCriticalStrikes(build) ? 1 : 0;
        }
        return new CriticalStrikeTally(BUILDS_PER_CELL, criticalStrikeChance / BUILDS_PER_CELL, chargedNodes, criticalStrikeNodes, criticalStrikePayoffs);
    }

    private static boolean onCriticalStrikes(SkillType type) {
        return NpcCriticalStrikeNodes.servesFocus(type, EVERY_FAMILY);
    }

    private static boolean payoffOnCriticalStrikes(NpcTreeBuild build) {
        for (AllocatedNode allocated : AllocatedNode.of(build.shipData())) {
            boolean payoff = build.steps().stream().anyMatch(step -> step.nodeId().equals(allocated.node().getId())
                    && step.outcome().startsWith(NpcBuildStep.PAYOFF));
            if (payoff) {
                return onCriticalStrikes(allocated.effectiveType());
            }
        }
        return false;
    }

    private static boolean isCharged(NpcTreeBuild build, AllocatedNode allocated) {
        SkillTier tier = allocated.node().getType().getTier();
        return tier != SkillTier.ROOT && !tier.isWormhole() && !build.shipData().isFleetGranted(allocated.node().getId());
    }

    private static String percent(int part, int whole) {
        return whole == 0 ? "-" : Math.round(100f * part / whole) + "%";
    }
}
