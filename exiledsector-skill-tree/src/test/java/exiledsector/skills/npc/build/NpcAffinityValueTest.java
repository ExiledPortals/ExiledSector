package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.AffinityScaling;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcAffinityValueTest {

    private static final double SCALED_NODE_WORTH = 2d;
    private static final SkillType ONE_LOW_TECH_STEP = typeWith("low_tech_affinity", SkillTier.SMALL,
            SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, AffinityScaling.LARGE_STEP);
    private static final SkillType HALF_A_LOW_TECH_STEP = typeWith("half_low_tech_affinity", SkillTier.SMALL,
            SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, AffinityScaling.LARGE_STEP / 2f);
    private static final SkillType SCALED_ARMOUR = typeWith("armour_per_low_tech", SkillTier.NOTABLE,
            SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 5f);

    private static SkillType typeWith(String typeId, SkillTier tier, SkillEffect effect, float magnitude) {
        return type(typeId, tier).effects(List.of(new SkillTypeEffect(effect, magnitude))).build();
    }

    private static NpcAffinityValue holding(SkillType... allocatedTypes) {
        NpcAffinityValue affinityValue = new NpcAffinityValue(HullSize.CRUISER);
        for (SkillType allocatedType : allocatedTypes) {
            affinityValue.record(allocatedType);
        }
        return affinityValue;
    }

    @Test
    void onlySmallNodesWhoseEveryEffectRaisesAnAffinityCountAsAffinityTravel() {
        NpcAffinityValue affinityValue = holding();
        SkillType affinityNotable = typeWith("affinity_notable", SkillTier.NOTABLE, SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, 10f);
        SkillType mixedSmall = type("mixed_small", SkillTier.SMALL).effects(List.of(
                new SkillTypeEffect(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, 10f), new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 5f)))
                .build();

        assertTrue(affinityValue.isAffinityTravel(ONE_LOW_TECH_STEP));
        assertFalse(affinityValue.isAffinityTravel(affinityNotable));
        assertFalse(affinityValue.isAffinityTravel(mixedSmall));
    }

    @Test
    void withoutAScaledNodeHeldAffinityTravelScoresLikePlainTravel() {
        NpcAffinityValue affinityValue = holding();

        assertFalse(affinityValue.readsSteps());
        assertEquals(NpcAffinityValue.PLAIN_TRAVEL_SCORE, affinityValue.score(ONE_LOW_TECH_STEP, type -> SCALED_NODE_WORTH), 1e-9);
    }

    @Test
    void affinityTravelEarnsHalfTheScaledNodesWorthForEachWholeStepItCompletes() {
        NpcAffinityValue affinityValue = holding(SCALED_ARMOUR);

        double wholeStep = affinityValue.score(ONE_LOW_TECH_STEP, type -> SCALED_NODE_WORTH);
        double halfStep = affinityValue.score(HALF_A_LOW_TECH_STEP, type -> SCALED_NODE_WORTH);

        assertEquals(NpcAffinityValue.PLAIN_TRAVEL_SCORE + SCALED_NODE_WORTH * NpcAffinityValue.SCALED_NODE_SHARE_PER_STEP, wholeStep, 1e-9);
        assertEquals(NpcAffinityValue.PLAIN_TRAVEL_SCORE, halfStep, 1e-9);
    }

    @Test
    void aRouteOfHalfStepsCompletesAStepOnItsSecondNode() {
        NpcAffinityValue affinityValue = holding(SCALED_ARMOUR);
        NpcAffinityValue.RouteAffinity first = affinityValue.extend(affinityValue.held(), HALF_A_LOW_TECH_STEP);
        NpcAffinityValue.RouteAffinity second = affinityValue.extend(first, HALF_A_LOW_TECH_STEP);

        assertEquals(NpcAffinityValue.PLAIN_TRAVEL_SCORE, affinityValue.score(affinityValue.held(), first, type -> SCALED_NODE_WORTH), 1e-9);
        assertEquals(NpcAffinityValue.PLAIN_TRAVEL_SCORE + SCALED_NODE_WORTH * NpcAffinityValue.SCALED_NODE_SHARE_PER_STEP,
                affinityValue.score(first, second, type -> SCALED_NODE_WORTH), 1e-9);
    }

    @Test
    void aScaledNodeWithTwoScalingsOnTheSameAffinityCountsOnce() {
        SkillType doublyScaled = type("doubly_scaled", SkillTier.NOTABLE).effects(List.of(
                new SkillTypeEffect(SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 5f),
                new SkillTypeEffect(SpecialSkillEffect.HULL_DAMAGE_TAKEN_PERCENT_PER_LOW_TECH_AFFINITY, -5f))).build();
        NpcAffinityValue affinityValue = holding(doublyScaled);

        assertEquals(NpcAffinityValue.PLAIN_TRAVEL_SCORE + SCALED_NODE_WORTH * NpcAffinityValue.SCALED_NODE_SHARE_PER_STEP,
                affinityValue.score(ONE_LOW_TECH_STEP, type -> SCALED_NODE_WORTH), 1e-9);
    }

    @Test
    void eachHeldScaledNodeAddsItsOwnWorth() {
        SkillType scaledHull = typeWith("hull_per_low_tech", SkillTier.NOTABLE, SpecialSkillEffect.HULL_DAMAGE_TAKEN_PERCENT_PER_LOW_TECH_AFFINITY,
                -5f);
        NpcAffinityValue affinityValue = holding(SCALED_ARMOUR, scaledHull);

        double score = affinityValue.score(ONE_LOW_TECH_STEP, type -> type == SCALED_ARMOUR ? 1d : 3d);

        assertEquals(NpcAffinityValue.PLAIN_TRAVEL_SCORE + (1d + 3d) * NpcAffinityValue.SCALED_NODE_SHARE_PER_STEP, score, 1e-9);
    }
}
