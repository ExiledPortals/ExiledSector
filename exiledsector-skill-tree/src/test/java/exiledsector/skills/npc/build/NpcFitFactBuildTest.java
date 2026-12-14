package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.TestCsv;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcFitFacts;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.npc.ship.NpcWeaponShare.WingShares;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFitFactBuildTest {

    private static final String ROOT = "root";
    private static final String ACCELERATOR = "accelerator";
    private static final String STIFF_MOUNTS = "stiff";
    private static final String ARMOUR_AMMUNITION = "armour";
    private static final String OPTICS = "optics";
    private static final String RIVAL = "rival";
    private static final ShipProfile FRIGATE = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT)
            .weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final ShipProfile BEAM_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT)
            .weaponKinds(Set.of(WeaponKind.ENERGY)).build();
    private static final ShipProfile BEAM_CARRIER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).fighterBays(3)
            .weaponKinds(Set.of(WeaponKind.ENERGY)).build();
    private static final NpcWeaponShare CANNONS = NpcWeaponShare.of(List.of(
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.HIGH_EXPLOSIVE),
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.HIGH_EXPLOSIVE)), WingShares.NONE);
    private static final List<FittedWeapon> TWO_BEAMS = List.of(
            new FittedWeapon(WeaponType.ENERGY, WeaponSize.MEDIUM, true, false, DamageType.ENERGY),
            new FittedWeapon(WeaponType.ENERGY, WeaponSize.MEDIUM, true, false, DamageType.ENERGY));
    private static final NpcFitFacts.Weights SLOW_CANNONS = new NpcFitFacts.Weights(4f, 4f, 4f, 0f, 4f, 0f, 4f, 0f, 0f, 0f, 0f, 0f, 0f, 0f);
    private static final NpcFitFacts.Weights FAST_CANNONS = new NpcFitFacts.Weights(4f, 4f, 0f, 0f, 4f, 0f, 4f, 0f, 0f, 0f, 0f, 0f, 0f, 0f);
    private static final NpcFitFacts.Weights SLOW_LIGHT_RECOILING_CANNONS = new NpcFitFacts.Weights(4f, 4f, 4f, 4f, 4f, 4f, 4f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f);
    private static final NpcFitFacts.Weights BEAMS = new NpcFitFacts.Weights(4f, 0f, 0f, 0f, 0f, 0f, 4f, 0f, 0f, 0f, 0f, 0f, 0f, 0f);
    private static final NpcHullFrame GUNSHIP_FRAME = new NpcHullFrame(false, false, 0, false);
    private static final NpcHullFrame CARRIER_FRAME = new NpcHullFrame(true, false, 3, false);
    private static final int SEEDS = 10;
    private static final int NODE_COUNT = 12;
    private static final int OUT_OF_DIRECTION_REACH = 9;

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.load("type", NpcNodeTags.DATA_PATH, NpcCohesionData.rows(NpcNodeTags.DATA_PATH), NpcNodeTags::load);
        NpcTestAnchors.install();
        SkillTree.register(TestTrees.unregistered(ROOT, registered(type("root_type", SkillTier.ROOT).build())));
    }

    private static void notable(String nodeId, String typeId, int distance, String... tags) {
        SkillTree.register(TestTrees.unregistered(nodeId, registered(type(typeId, SkillTier.NOTABLE).tags(List.of(tags)).build()),
                chain(nodeId + "_", distance)));
    }

    private static String chain(String prefix, int length) {
        String previous = ROOT;
        for (int i = 1; i <= length; i++) {
            String nodeId = prefix + i;
            SkillTree.register(TestTrees.unregistered(nodeId, registered(type(nodeId + "_type", SkillTier.SMALL).build()), previous));
            previous = nodeId;
        }
        return previous;
    }

    private static NpcTreeBuild generate(NpcFitFacts.Weights weights, long seed) {
        return generate(FRIGATE, CANNONS.withFitFacts(new NpcFitFacts(true, weights, 0f, 0f)), GUNSHIP_FRAME, NpcBuildQuality.FACTION, seed);
    }

    private static NpcTreeBuild generate(ShipProfile profile, NpcWeaponShare weaponShare, NpcHullFrame hullFrame, NpcBuildQuality quality,
                                         long seed) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(profile, NODE_COUNT).build().withFleetBuild(weaponShare, null)
                .withHullFrame(hullFrame).withFittedWeapons(List.of(), quality);
        return NpcSkillTreeBuilder.generate(request, new Random(seed));
    }

    private static List<String> goalOrder(NpcTreeBuild build) {
        List<String> goals = new ArrayList<>();
        for (NpcBuildStep step : build.steps()) {
            if (NpcBuildStep.GOAL.equals(step.outcome())) {
                goals.add(step.nodeId());
            }
        }
        return goals;
    }

    @Test
    void aFirstRowLeadsTheGoalsWhenTheFitNeedsTheNode() {
        notable(ACCELERATOR, "particle_accelerator", 3);
        notable(RIVAL, "rival_type", 1);

        for (long seed = 1; seed <= SEEDS; seed++) {
            assertEquals(List.of(ACCELERATOR, RIVAL), goalOrder(generate(SLOW_CANNONS, seed)), "seed " + seed);
        }
    }

    @Test
    void withoutTheFactTheNodeCompetesOnScore() {
        notable(ACCELERATOR, "particle_accelerator", 3);
        notable(RIVAL, "rival_type", 1);
        Set<List<String>> orders = new HashSet<>();
        for (long seed = 1; seed <= SEEDS * 3; seed++) {
            orders.add(goalOrder(generate(FAST_CANNONS, seed)));
        }

        assertTrue(orders.contains(List.of(RIVAL, ACCELERATOR)), "orders " + orders);
    }

    @Test
    void aNeverRowKeepsTheNodeOutOfEveryBuildTheFitCannotUse() {
        notable(ACCELERATOR, "particle_accelerator", 3);
        notable(RIVAL, "rival_type", 1);
        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(BEAMS, seed);

            assertEquals(List.of(RIVAL), goalOrder(build), "seed " + seed);
            assertFalse(build.shipData().isAllocated(ACCELERATOR), "seed " + seed);
        }
    }

    @Test
    void aBuildTakesAtMostTwoFirstGoalsAndTheRestCompeteOnScore() {
        notable(ACCELERATOR, "particle_accelerator", 1);
        notable(STIFF_MOUNTS, "stiff_mounts", 1);
        notable(ARMOUR_AMMUNITION, "anti_armor_ammunition", 1);
        notable(RIVAL, "rival_type", 1);
        Set<String> firstRowNodes = Set.of(ACCELERATOR, STIFF_MOUNTS, ARMOUR_AMMUNITION);
        boolean rivalBeatAFirstRow = false;
        for (long seed = 1; seed <= SEEDS * 3; seed++) {
            List<String> goals = goalOrder(generate(SLOW_LIGHT_RECOILING_CANNONS, seed));

            assertTrue(firstRowNodes.containsAll(goals.subList(0, 2)), "seed " + seed + ": " + goals);
            rivalBeatAFirstRow |= RIVAL.equals(goals.get(2));
        }
        assertTrue(rivalBeatAFirstRow);
    }

    @Test
    void aFirstRowBeyondTheDirectionAllowanceCompetesOnScore() {
        notable(ACCELERATOR, "particle_accelerator", OUT_OF_DIRECTION_REACH);
        notable(RIVAL, "rival_type", 1);
        boolean rivalLed = false;
        for (long seed = 1; seed <= SEEDS * 3; seed++) {
            List<String> goals = goalOrder(generate(SLOW_CANNONS, seed));
            rivalLed |= !goals.isEmpty() && RIVAL.equals(goals.get(0));
        }

        assertTrue(rivalLed);
    }

    @Test
    void aPureCarrierTakesNoRangeNodeFirst() {
        notable(OPTICS, "advanced_optics", 1);
        notable(RIVAL, "rival_type", 1);
        NpcWeaponShare carrierBeams = NpcWeaponShare.of(TWO_BEAMS, new WingShares(0f, 0f));
        NpcWeaponShare gunshipBeams = NpcWeaponShare.of(TWO_BEAMS, WingShares.NONE);
        boolean carrierRivalLed = false;
        for (long seed = 1; seed <= SEEDS * 3; seed++) {
            List<String> gunshipGoals = goalOrder(generate(BEAM_CRUISER, gunshipBeams, GUNSHIP_FRAME, NpcBuildQuality.FACTION, seed));
            List<String> carrierGoals = goalOrder(generate(BEAM_CARRIER, carrierBeams, CARRIER_FRAME, NpcBuildQuality.FACTION, seed));

            assertEquals(OPTICS, gunshipGoals.get(0), "seed " + seed);
            carrierRivalLed |= !carrierGoals.isEmpty() && RIVAL.equals(carrierGoals.get(0));
        }
        assertTrue(carrierRivalLed);
    }

    @Test
    void anEliteBuildNeverTakesAnOffFocusFirstRow() {
        notable(ACCELERATOR, "particle_accelerator", 1, "missile");
        notable(RIVAL, "rival_type", 1);
        NpcWeaponShare slowCannons = CANNONS.withFitFacts(new NpcFitFacts(true, SLOW_CANNONS, 0f, 0f));
        for (long seed = 1; seed <= SEEDS; seed++) {
            NpcTreeBuild build = generate(FRIGATE, slowCannons, GUNSHIP_FRAME, NpcBuildQuality.ELITE, seed);

            assertFalse(build.shipData().isAllocated(ACCELERATOR), "seed " + seed);
        }
    }
}
