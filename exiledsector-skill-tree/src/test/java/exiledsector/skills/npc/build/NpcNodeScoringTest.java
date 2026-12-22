package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.TestCsv;
import exiledsector.skills.AffinityScaling;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.scoring.NpcMobility;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcFastHulls;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcNodeScoringTest {

    private static final int BUDGET = 20;
    private static final ShipProfile SHIELDED_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(500f).build();
    private static final NpcWeaponShare CANNONS = NpcWeaponShare.of(List.of(
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC)), NpcWeaponShare.WingShares.NONE);
    private static final ShipProfile SHIELDLESS_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.NONE).baseArmor(500f).build();

    private record Scorer(NpcBuildContext context, NpcNodeScoring scoring) {

        double score(SkillType type) {
            SkillNode node = TestTrees.unregistered(type.getId() + "_node", type);
            return scoring.score(node, null);
        }
    }

    private static Scorer scorerDefendingWith(ShipProfile layerProfile, NpcDefenceLayer expectedLayer) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(SHIELDED_CRUISER, BUDGET).build();
        NpcBuildContext context = new NpcBuildContext(request, NpcTreeRoots.emptyTree(), new Random(1L));
        NpcNodeScoring scoring = new NpcNodeScoring(context, request);
        NpcBuildIdentity identity = NpcBuildIdentity.focusOf(NpcWeaponShare.NONE, new NpcHullFrame(false, false, 0, false))
                .withRole(null, layerProfile, false, new Random(1L), NpcSupplements.Source.NO_GAPS);
        assertEquals(Set.of(expectedLayer), identity.layers());
        context.installIdentity(identity);
        return new Scorer(context, scoring);
    }

    private static Scorer cannonScorer(NpcBuildQuality quality) {
        Scorer scorer = cannonScorerBeforeRoles(quality);
        scorer.context().installIdentity(NpcBuildIdentity.focusOf(CANNONS, new NpcHullFrame(false, false, 0, false))
                .withRole(null, SHIELDED_CRUISER, false, new Random(1L), NpcSupplements.Source.NO_GAPS));
        return scorer;
    }

    private static Scorer cannonScorerBeforeRoles(NpcBuildQuality quality) {
        return cannonScorerBeforeRoles(quality, null);
    }

    private static Scorer cannonScorerOn(String hullId) {
        Scorer scorer = cannonScorerBeforeRoles(NpcBuildQuality.FACTION, hullId);
        scorer.context().installIdentity(NpcBuildIdentity.focusOf(CANNONS, new NpcHullFrame(false, false, 0, false))
                .withRole(null, SHIELDED_CRUISER, false, new Random(1L), NpcSupplements.Source.NO_GAPS));
        return scorer;
    }

    private static Scorer cannonScorerBeforeRoles(NpcBuildQuality quality, String hullId) {
        NpcBuildRequest request = NpcBuildRequestFixture.of(SHIELDED_CRUISER, BUDGET).hullId(hullId).build().withFittedWeapons(List.of(), quality);
        NpcBuildContext context = new NpcBuildContext(request, NpcTreeRoots.emptyTree(), new Random(1L));
        return new Scorer(context, new NpcNodeScoring(context, request));
    }

    @Test
    void mobilityNodesScoreAtAFractionOnFastHullsAndOtherNodesAreUntouched() {
        SkillType speedNode = registered(type("damped_speed", SkillTier.SMALL).tags(List.of("mobility")).build());
        SkillType hullNode = registered(type("undamped_hull", SkillTier.SMALL).tags(List.of("hull")).build());
        try (MockedStatic<NpcFastHulls> fastHulls = Mockito.mockStatic(NpcFastHulls.class)) {
            fastHulls.when(() -> NpcFastHulls.fast("fast_hull")).thenReturn(true);
            Scorer slow = cannonScorerOn("slow_hull");
            Scorer fast = cannonScorerOn("fast_hull");

            assertTrue(slow.score(speedNode) > 0d);
            assertEquals(NpcMobility.FAST_HULL_FRACTION * slow.score(speedNode), fast.score(speedNode), 1e-6);
            assertEquals(slow.score(hullNode), fast.score(hullNode), 1e-9);
        }
    }

    @Test
    void lowQualityBuildsCutOffFocusAndOffLayerNodesAtHalfStrength() {
        SkillType missileNode = registered(type("quality_missile", SkillTier.SMALL).tags(List.of("missile")).build());
        SkillType armourNode = registered(type("quality_armour", SkillTier.SMALL).tags(List.of("armour")).build());
        Scorer low = cannonScorer(NpcBuildQuality.LOW);
        Scorer faction = cannonScorer(NpcBuildQuality.FACTION);

        assertEquals(0.6d / 0.2d, low.score(missileNode) / faction.score(missileNode), 1e-6);
        assertEquals(0.65d / 0.3d, low.score(armourNode) / faction.score(armourNode), 1e-6);
    }

    @Test
    void eliteBuildsShunOffFocusNodesOnceTheIdentityIsFinalButRouteThroughThemAtTheUsualCost() {
        SkillType missileNode = registered(type("shunned_missile", SkillTier.SMALL).tags(List.of("missile")).build());
        SkillType hullNode = registered(type("unshunned_hull", SkillTier.SMALL).tags(List.of("hull")).build());
        SkillNode missile = TestTrees.unregistered("shunned_missile_node", missileNode);
        SkillNode hull = TestTrees.unregistered("unshunned_hull_node", hullNode);
        Scorer eliteBeforeRoles = cannonScorerBeforeRoles(NpcBuildQuality.UNCAPPED);
        Scorer elite = cannonScorer(NpcBuildQuality.UNCAPPED);
        Scorer faction = cannonScorer(NpcBuildQuality.FACTION);

        assertFalse(eliteBeforeRoles.scoring().shuns(missile, null));
        assertEquals(List.of(true, false, false), List.of(elite.scoring().shuns(missile, null), elite.scoring().shuns(hull, null),
                faction.scoring().shuns(missile, null)));
        assertEquals(faction.score(missileNode), elite.score(missileNode), 1e-9);
        assertEquals(faction.scoring().newSearchScores().stepCost(missile, null), elite.scoring().newSearchScores().stepCost(missile, null));
    }

    @Test
    void powerMultipliesNotableScoresMostForEliteHalfwayForFactionAndNotForLowBuilds() throws Exception {
        SkillType buildDefining = registered(type("powered_notable", SkillTier.NOTABLE).tags(List.of("hull")).build());
        SkillType utility = registered(type("utility_notable", SkillTier.NOTABLE).tags(List.of("hull")).build());
        TestCsv.load("type", NpcNodeTags.DATA_PATH, new JSONArray("""
                [{"type": "powered_notable", "power": "1.6"},
                 {"type": "utility_notable", "power": "0.6"}]"""), NpcNodeTags::load);

        List<Double> ratios = new ArrayList<>();
        for (NpcBuildQuality quality : NpcBuildQuality.values()) {
            Scorer scorer = cannonScorer(quality);
            ratios.add(scorer.score(buildDefining) / scorer.score(utility));
        }

        assertEquals(1d, ratios.get(0), 1e-6);
        assertEquals(1.3d / 0.8d, ratios.get(1), 1e-6);
        assertEquals(1.9d / 0.4d, ratios.get(2), 1e-6);
    }

    @Test
    void aNodeForAnotherDefenceLayerScoresAtTheOffLayerFraction() {
        SkillType armourNode = registered(type("armour_node", SkillTier.SMALL).tags(List.of("armour")).build());
        SkillType hullNode = registered(type("hull_node", SkillTier.SMALL).tags(List.of("hull")).build());
        Scorer shieldBuild = scorerDefendingWith(SHIELDED_CRUISER, NpcDefenceLayer.SHIELD);
        Scorer armourBuild = scorerDefendingWith(SHIELDLESS_CRUISER, NpcDefenceLayer.ARMOUR);

        assertEquals(NpcNodeScoring.OFF_LAYER_FRACTION, shieldBuild.score(armourNode) / armourBuild.score(armourNode), 1e-6);
        assertEquals(1d, shieldBuild.score(hullNode) / armourBuild.score(hullNode), 1e-6);
    }

    @Test
    void aPhaseNodeScoresNothingAndIsShunnedOnAShipThatCannotPhase() {
        SkillType phaseNode = registered(type("phase_node", SkillTier.SMALL).tags(List.of("phase")).build());
        Scorer shieldBuild = scorerDefendingWith(SHIELDED_CRUISER, NpcDefenceLayer.SHIELD);
        SkillNode node = TestTrees.unregistered("phase_node_node", phaseNode);

        assertEquals(0d, shieldBuild.score(phaseNode));
        assertTrue(shieldBuild.scoring().shuns(node, null));
    }

    @Test
    void affinityTravelTowardAnOffLayerScaledNodeEarnsTheCutWorth() {
        SkillType scaledArmour = registered(type("scaled_armour", SkillTier.NOTABLE).tags(List.of("armour"))
                .effects(List.of(new SkillTypeEffect(SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 5f))).build());
        SkillType affinityStep = registered(type("affinity_step", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, AffinityScaling.LARGE_STEP))).build());
        Scorer shieldBuild = scorerDefendingWith(SHIELDED_CRUISER, NpcDefenceLayer.SHIELD);
        Scorer armourBuild = scorerDefendingWith(SHIELDLESS_CRUISER, NpcDefenceLayer.ARMOUR);
        shieldBuild.context().affinityValue().record(scaledArmour);
        armourBuild.context().affinityValue().record(scaledArmour);

        double shieldGain = shieldBuild.score(affinityStep) - NpcAffinityValue.PLAIN_TRAVEL_SCORE;
        double armourGain = armourBuild.score(affinityStep) - NpcAffinityValue.PLAIN_TRAVEL_SCORE;

        assertEquals(NpcNodeScoring.OFF_LAYER_FRACTION, shieldGain / armourGain, 1e-6);
    }

    @Test
    void supplementNodesScoreLikeFocusNodesUntilTheirShareIsFullThenAsOffFocus() {
        SkillType missileArmour = registered(type("missile_armour", SkillTier.SMALL).tags(List.of("missile", "high_explosive")).build());
        NpcSupplements.Source harpoonSupplement = (identity, roleId) -> new NpcSupplements(List.of(new NpcSupplements.Supplement(
                NpcWeaponFamily.MISSILE, Set.of("harpoon"), Set.of("armour_cracking"), Set.of("high_explosive"))), NpcSupplements.SHARE_CAP);
        NpcBuildRequest request = NpcBuildRequestFixture.of(SHIELDED_CRUISER, BUDGET).build();
        NpcBuildContext context = new NpcBuildContext(request, NpcTreeRoots.emptyTree(), new Random(1L));
        NpcNodeScoring scoring = new NpcNodeScoring(context, request);
        context.installIdentity(NpcBuildIdentity.focusOf(CANNONS, new NpcHullFrame(false, false, 0, false))
                .withRole(null, SHIELDED_CRUISER, false, new Random(1L), harpoonSupplement));
        SkillNode candidate = TestTrees.unregistered("missile_armour_node", missileArmour);
        SkillType hull = registered(type("plain_hull", SkillTier.SMALL).tags(List.of("hull")).build());
        assertFalse(scoring.suppliesGoal(candidate, null));
        for (int placed = 0; placed < 19; placed++) {
            context.recordPlaced(TestTrees.unregistered("hull_" + placed, hull), hull);
        }
        double withRoom = scoring.score(candidate, null);
        assertTrue(scoring.suppliesGoal(candidate, null));

        int placedSupplements = 0;
        while (scoring.suppliesGoal(candidate, null) && placedSupplements < BUDGET) {
            context.recordPlaced(TestTrees.unregistered("placed_" + placedSupplements, missileArmour), missileArmour);
            placedSupplements++;
        }

        assertEquals((int) Math.floor((19 + placedSupplements) * NpcSupplements.SHARE_CAP), placedSupplements);
        assertEquals(NpcNodeScoring.OFF_FOCUS_FRACTION, scoring.score(candidate, null) / withRoom, 1e-6);
        assertFalse(scoring.suppliesGoal(candidate, null));
    }

    @Test
    void aRouteWhoseSupplementNodesWouldPassTheShareOfChargedNodesIsRefused() {
        SkillType missileArmour = registered(type("route_missile_armour", SkillTier.SMALL).tags(List.of("missile", "high_explosive")).build());
        SkillType hull = registered(type("route_hull", SkillTier.SMALL).tags(List.of("hull")).build());
        NpcSupplements.Source harpoonSupplement = (identity, roleId) -> new NpcSupplements(List.of(new NpcSupplements.Supplement(
                NpcWeaponFamily.MISSILE, Set.of("harpoon"), Set.of("armour_cracking"), Set.of("high_explosive"))), NpcSupplements.SHARE_CAP);
        NpcBuildRequest request = NpcBuildRequestFixture.of(SHIELDED_CRUISER, BUDGET).build();
        NpcBuildContext context = new NpcBuildContext(request, NpcTreeRoots.emptyTree(), new Random(1L));
        context.installIdentity(NpcBuildIdentity.focusOf(CANNONS, new NpcHullFrame(false, false, 0, false))
                .withRole(null, SHIELDED_CRUISER, false, new Random(1L), harpoonSupplement));
        for (int placed = 0; placed < 14; placed++) {
            context.recordPlaced(TestTrees.unregistered("route_hull_" + placed, hull), hull);
        }

        assertTrue(context.routeKeepsSupplementShare(route("fits", missileArmour, 3, hull, 3)));
        assertFalse(context.routeKeepsSupplementShare(route("passes", missileArmour, 4, hull, 2)));
        assertTrue(context.routeKeepsSupplementShare(route("plain", missileArmour, 0, hull, 6)));
    }

    private static List<NpcPathStep> route(String routeId, SkillType supplementType, int supplementSteps, SkillType plainType, int plainSteps) {
        List<NpcPathStep> steps = new ArrayList<>();
        for (int step = 0; step < plainSteps; step++) {
            steps.add(new NpcPathStep(TestTrees.unregistered(routeId + "_plain_" + step, plainType), null, false));
        }
        for (int step = 0; step < supplementSteps; step++) {
            steps.add(new NpcPathStep(TestTrees.unregistered(routeId + "_supplement_" + step, supplementType), null, false));
        }
        return steps;
    }
}
