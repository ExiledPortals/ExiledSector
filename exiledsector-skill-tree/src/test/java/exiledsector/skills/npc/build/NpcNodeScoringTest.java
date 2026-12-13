package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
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
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import org.junit.jupiter.api.Test;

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
        NpcNodeBudget budget = new NpcNodeBudget(context, BUDGET, request.freedOp());
        NpcNodeScoring scoring = new NpcNodeScoring(context, budget, new NpcFactionVolume(context, budget, request), request);
        NpcBuildIdentity identity = NpcBuildIdentity.focusOf(NpcWeaponShare.NONE, new NpcHullFrame(false, false, 0, false))
                .withRole(null, layerProfile, false, new Random(1L), NpcSupplements.Source.NO_GAPS);
        assertEquals(Set.of(expectedLayer), identity.layers());
        context.installIdentity(identity);
        return new Scorer(context, scoring);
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
        NpcNodeBudget budget = new NpcNodeBudget(context, BUDGET, request.freedOp());
        NpcNodeScoring scoring = new NpcNodeScoring(context, budget, new NpcFactionVolume(context, budget, request), request);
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
