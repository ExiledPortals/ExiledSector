package exiledsector.skills;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AffinityStepsTest {

    private static final SkillEffect LOW_TECH = SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT;
    private static final SkillEffect HIGH_TECH = SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT;
    private static final SkillEffect MIDLINE = SpecialSkillEffect.MIDLINE_AFFINITY_FLAT;

    private static Map<SkillEffect, Float> bonuses(SkillEffect affinity, float total) {
        Map<SkillEffect, Float> bonuses = new LinkedHashMap<>();
        AffinitySteps.bonuses(Map.of(affinity, total)).forEach(bonus -> bonuses.put(bonus.effect(), bonus.magnitude()));
        return bonuses;
    }

    private static EffectContribution node(SkillEffect affinity, float amount) {
        return EffectContribution.scaledPermanent("node", "node_", List.of(new SkillTypeEffect(affinity, amount)));
    }

    private static Map<SkillEffect, Float> scaled(List<EffectContribution> contributions) {
        Map<SkillEffect, Float> bonuses = new LinkedHashMap<>();
        AffinitySteps.scaledBonuses(contributions, AffinitySteps.totals(contributions)).forEach(bonus -> bonuses.put(bonus.effect(), bonus.magnitude()));
        return bonuses;
    }

    static Stream<Arguments> affinitySteps() {
        return AffinitySteps.affinities().stream().flatMap(affinity -> AffinitySteps.stepsFor(affinity).stream()
                .map(step -> Arguments.of(affinity.name() + " " + step.effect().name(), affinity, step)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("affinitySteps")
    void anAffinityGrantsEachStepsBonusOncePerWholeStep(String row, SkillEffect affinity, AffinitySteps.Step step) {
        assertEquals(Map.of(), bonuses(affinity, 0f));
        assertNull(bonuses(affinity, step.size() - 1f).get(step.effect()));
        assertEquals(step.bonusPerStep(), bonuses(affinity, step.size()).get(step.effect()));
        assertEquals(step.bonusPerStep(), bonuses(affinity, 2f * step.size() - 1f).get(step.effect()));
        assertEquals((float) Math.floor(100f / step.size()) * step.bonusPerStep(), bonuses(affinity, 100f).get(step.effect()));
    }

    @Test
    void differentAffinitiesStackTheirSharedBonuses() {
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        totals.put(LOW_TECH, 5f);
        totals.put(MIDLINE, 5f);
        Map<SkillEffect, Float> stacked = new LinkedHashMap<>();
        AffinitySteps.bonuses(totals).forEach(bonus -> stacked.put(bonus.effect(), bonus.magnitude()));

        assertEquals(bonuses(LOW_TECH, 5f).get(DefenseSkillEffect.HULL_MULT) + bonuses(MIDLINE, 5f).get(DefenseSkillEffect.HULL_MULT),
                stacked.get(DefenseSkillEffect.HULL_MULT));
    }

    @Test
    void effectTotalsSeeTheSteppedBonusesNextToTheAffinityItself() {
        EffectTotals totals = EffectTotals.of(List.of(node(LOW_TECH, 15f), node(HIGH_TECH, 4f)), 1f);
        Map<SkillEffect, Float> permanent = totals.groups().get(0).totals();
        Map<SkillEffect, Float> stepped = new LinkedHashMap<>();
        AffinitySteps.bonuses(Map.of(LOW_TECH, 15f, HIGH_TECH, 4f)).forEach(bonus -> stepped.put(bonus.effect(), bonus.magnitude()));

        assertEquals(15f, permanent.get(LOW_TECH));
        assertEquals(4f, permanent.get(HIGH_TECH));
        assertEquals(stepped, totals.pooledMultipliers());
        assertTrue(totals.contributions().stream().anyMatch(contribution -> contribution.origin() instanceof AffinitySteps.Origin));
    }

    static Stream<Arguments> affinityScaledEffects() {
        return Stream.of(
                Arguments.of(SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 1f, List.of(node(LOW_TECH, 25f), node(HIGH_TECH, 9f)), 25f),
                Arguments.of(SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 1f, List.of(node(HIGH_TECH, 9f), node(MIDLINE, 6f)), 0f),
                Arguments.of(SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 1f, List.of(node(LOW_TECH, 9f)), 9f),
                Arguments.of(SpecialSkillEffect.FIGHTER_DAMAGE_TAKEN_MULT_PER_AFFINITY, -1f, List.of(node(LOW_TECH, 25f), node(HIGH_TECH, 9f)), 34f),
                Arguments.of(SpecialSkillEffect.FIGHTER_DAMAGE_TAKEN_MULT_PER_AFFINITY, -1f, List.of(node(HIGH_TECH, 9f), node(MIDLINE, 6f)), 15f),
                Arguments.of(SpecialSkillEffect.FIGHTER_DAMAGE_TAKEN_MULT_PER_AFFINITY, -1f, List.of(node(LOW_TECH, 9f)), 9f),
                Arguments.of(SpecialSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT_PER_MIDLINE_AFFINITY, 1f,
                        List.of(node(MIDLINE, 37f), node(LOW_TECH, 40f)), 37f),
                Arguments.of(SpecialSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT_PER_MIDLINE_AFFINITY, 1f, List.of(node(MIDLINE, 4f)), 4f),
                Arguments.of(SpecialSkillEffect.NON_POINT_DEFENSE_WEAPON_DAMAGE_PERCENT_PER_MIDLINE_AFFINITY, -1f,
                        List.of(node(MIDLINE, 37f), node(LOW_TECH, 40f)), 37f),
                Arguments.of(SpecialSkillEffect.NON_POINT_DEFENSE_WEAPON_DAMAGE_PERCENT_PER_MIDLINE_AFFINITY, -1f, List.of(node(MIDLINE, 4f)), 4f),
                Arguments.of(SpecialSkillEffect.MISSILE_HIT_RIFT_SERIES_CHANCE_PERCENT_PER_HIGHEST_AFFINITY, 1f,
                        List.of(node(LOW_TECH, 14f), node(HIGH_TECH, 21f), node(MIDLINE, 19f)), 21f),
                Arguments.of(SpecialSkillEffect.MISSILE_HIT_RIFT_SERIES_CHANCE_PERCENT_PER_HIGHEST_AFFINITY, 1f,
                        List.of(node(LOW_TECH, 4f), node(MIDLINE, 4f)), 4f),
                Arguments.of(SpecialSkillEffect.NAV_RATING_PER_HIGH_TECH_AFFINITY, 1f, List.of(node(HIGH_TECH, 35f), node(HIGH_TECH, 70f)), 105f),
                Arguments.of(SpecialSkillEffect.NAV_RATING_PER_HIGH_TECH_AFFINITY, 1f, List.of(node(HIGH_TECH, 49f), node(LOW_TECH, 60f)), 49f),
                Arguments.of(SpecialSkillEffect.ADAPTIVE_DAMAGE_TYPE_CHANCE_PERCENT_PER_HIGH_TECH_AFFINITY, 1f,
                        List.of(node(HIGH_TECH, 24f), node(LOW_TECH, 30f)), 24f),
                Arguments.of(SpecialSkillEffect.ADAPTIVE_DAMAGE_TYPE_CHANCE_PERCENT_PER_HIGH_TECH_AFFINITY, 1f, List.of(node(HIGH_TECH, 4f)), 4f),
                Arguments.of(SpecialSkillEffect.ARMOR_PERCENT_PER_HIGH_TECH_AFFINITY, 1f, List.of(node(HIGH_TECH, 35f), node(LOW_TECH, 40f)), 35f),
                Arguments.of(SpecialSkillEffect.ARMOR_PERCENT_PER_HIGH_TECH_AFFINITY, 1f, List.of(node(LOW_TECH, 40f)), 0f));
    }

    @ParameterizedTest(name = "{0} counting {3} affinity")
    @MethodSource("affinityScaledEffects")
    void anAffinityScaledEffectAddsItsTargetOncePerWholeStepOfTheAffinityItCounts(SpecialSkillEffect effect, float perStep,
            List<EffectContribution> nodes, float countedAffinity) {
        EffectContribution item = EffectContribution.scaledPermanent("item", "item_", List.of(new SkillTypeEffect(effect, perStep)));
        List<EffectContribution> contributions = new ArrayList<>(nodes);
        contributions.add(0, item);
        int steps = (int) Math.floor(countedAffinity / effect.affinityScaling().stepSize());

        assertEquals(steps == 0 ? Map.of() : Map.of(effect.affinityScaling().target(), perStep * steps), scaled(contributions));
    }

    @Test
    void theEqualAffinityBonusAppliesOnlyWhileTheFinalTotalsAreAllEqual() {
        EffectContribution notable = EffectContribution.scaledPermanent("notable", "notable_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.WEAPON_DAMAGE_PERCENT_WHILE_AFFINITIES_EQUAL, 20f)));
        EffectContribution exchange = EffectContribution.scaledPermanent("exchange", "exchange_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.AFFINITY_EXCHANGE_TO_HIGH_TECH_PERCENT, 50f)));
        SkillEffect weaponDamage = SpecialSkillEffect.WEAPON_DAMAGE_PERCENT_WHILE_AFFINITIES_EQUAL.affinityScaling().target();

        assertEquals("WEAPON_DAMAGE_PERCENT", weaponDamage.name());
        assertEquals(Map.of(weaponDamage, 20f), scaled(List.of(notable, node(LOW_TECH, 15f), node(HIGH_TECH, 15f), node(MIDLINE, 15f))));
        assertEquals(Map.of(), scaled(List.of(notable, node(LOW_TECH, 15f), node(HIGH_TECH, 10f), node(MIDLINE, 15f))));
        assertEquals(Map.of(), scaled(List.of(notable, node(LOW_TECH, 15f), node(HIGH_TECH, 15f))));
        assertEquals(Map.of(), scaled(List.of(notable, exchange, node(LOW_TECH, 15f), node(HIGH_TECH, 15f), node(MIDLINE, 15f))));
    }

    @Test
    void anEqualityToleranceLetsTheEqualAffinityBonusApplyWhileAllTotalsAreWithinItOfEachOther() {
        EffectContribution integratedNotable = EffectContribution.scaledPermanent("notable", "notable_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.WEAPON_DAMAGE_PERCENT_WHILE_AFFINITIES_EQUAL, 20f),
                new SkillTypeEffect(SpecialSkillEffect.AFFINITY_EQUALITY_TOLERANCE_FLAT, 5f)));
        SkillEffect weaponDamage = SpecialSkillEffect.WEAPON_DAMAGE_PERCENT_WHILE_AFFINITIES_EQUAL.affinityScaling().target();

        assertEquals(5f, AffinitySteps.equalTolerance(List.of(integratedNotable, node(LOW_TECH, 15f))));
        assertEquals(Map.of(weaponDamage, 20f), scaled(List.of(integratedNotable, node(LOW_TECH, 15f), node(HIGH_TECH, 10f), node(MIDLINE, 12f))));
        assertEquals(Map.of(), scaled(List.of(integratedNotable, node(LOW_TECH, 15f), node(HIGH_TECH, 9f), node(MIDLINE, 12f))));
        assertEquals(Map.of(), scaled(List.of(integratedNotable, node(LOW_TECH, 10f), node(HIGH_TECH, 5f), node(MIDLINE, 15f))));
    }

    @Test
    void perSModAffinityGoesToTheHighestAndLowestAsHighestRaisesTheLowestAfterwards() {
        EffectContribution vault = EffectContribution.scaledPermanent("vault", "vault_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.HIGHEST_AFFINITY_FLAT_PER_S_MOD, 6f)));
        EffectContribution absence = EffectContribution.scaledPermanent("absence", "absence_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.LOWEST_AFFINITY_AS_HIGHEST, 1f)));

        assertEquals(Map.of(LOW_TECH, 10f, HIGH_TECH, 21f), AffinitySteps.totals(List.of(vault, node(LOW_TECH, 10f), node(HIGH_TECH, 15f))));
        Map<SkillEffect, Float> raised = AffinitySteps.totals(List.of(vault, absence, node(LOW_TECH, 10f), node(HIGH_TECH, 15f)));
        assertEquals(21f, raised.get(HIGH_TECH));
        assertEquals(21f, raised.get(MIDLINE));
        assertEquals(10f, raised.get(LOW_TECH));
    }

    @Test
    void increasedLowTechAffinityScalesTheSummedLowTechBeforeSModsAndExchanges() {
        EffectContribution bellows = EffectContribution.scaledPermanent("bellows", "bellows_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.LOW_TECH_AFFINITY_PERCENT, 10f),
                new SkillTypeEffect(SpecialSkillEffect.LOW_TECH_AFFINITY_PERCENT, 10f)));
        EffectContribution vault = EffectContribution.scaledPermanent("vault", "vault_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.HIGHEST_AFFINITY_FLAT_PER_S_MOD, 6f)));
        EffectContribution exchange = EffectContribution.scaledPermanent("exchange", "exchange_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.AFFINITY_EXCHANGE_TO_HIGH_TECH_PERCENT, 50f)));

        assertEquals(Map.of(LOW_TECH, 36f, HIGH_TECH, 5f), AffinitySteps.totals(List.of(bellows, node(LOW_TECH, 10f), node(LOW_TECH, 20f),
                node(HIGH_TECH, 5f))));
        assertEquals(Map.of(LOW_TECH, 42f, HIGH_TECH, 5f), AffinitySteps.totals(List.of(bellows, vault, node(LOW_TECH, 30f), node(HIGH_TECH, 5f))));
        assertEquals(Map.of(LOW_TECH, 0f, HIGH_TECH, 23f), AffinitySteps.totals(List.of(bellows, exchange, node(LOW_TECH, 30f), node(HIGH_TECH, 5f))));
        assertEquals(Map.of(HIGH_TECH, 5f), AffinitySteps.totals(List.of(bellows, node(HIGH_TECH, 5f))));
    }

    @Test
    void increasedHighTechAndMidlineAffinityEachScaleOnlyTheirOwnSummedAffinity() {
        EffectContribution mastery = EffectContribution.scaledPermanent("mastery", "mastery_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.HIGH_TECH_AFFINITY_PERCENT, 8f),
                new SkillTypeEffect(SpecialSkillEffect.MIDLINE_AFFINITY_PERCENT, 50f)));

        Map<SkillEffect, Float> totals = AffinitySteps.totals(List.of(mastery, node(HIGH_TECH, 20f), node(HIGH_TECH, 5f),
                node(MIDLINE, 10f), node(LOW_TECH, 10f)));
        assertEquals(27f, totals.get(HIGH_TECH), 1e-4f);
        assertEquals(15f, totals.get(MIDLINE), 1e-4f);
        assertEquals(10f, totals.get(LOW_TECH), 1e-4f);
    }

    @Test
    void anExchangeEmptiesTheOtherTwoAffinitiesIntoItsOwnAtItsShareAfterLowestAsHighest() {
        EffectContribution exchange = EffectContribution.scaledPermanent("exchange", "exchange_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.AFFINITY_EXCHANGE_TO_HIGH_TECH_PERCENT, 50f)));
        EffectContribution absence = EffectContribution.scaledPermanent("absence", "absence_", List.of(
                new SkillTypeEffect(SpecialSkillEffect.LOWEST_AFFINITY_AS_HIGHEST, 1f)));

        assertEquals(Map.of(LOW_TECH, 0f, HIGH_TECH, 20f, MIDLINE, 0f),
                AffinitySteps.totals(List.of(exchange, node(LOW_TECH, 20f), node(MIDLINE, 10f), node(HIGH_TECH, 5f))));
        assertEquals(Map.of(LOW_TECH, 0f, HIGH_TECH, 5f), AffinitySteps.totals(List.of(exchange, node(LOW_TECH, -4f), node(HIGH_TECH, 5f))));
        Map<SkillEffect, Float> raisedFirst = AffinitySteps.totals(List.of(exchange, absence, node(LOW_TECH, 20f), node(HIGH_TECH, 5f)));
        assertEquals(25f, raisedFirst.get(HIGH_TECH));
        assertEquals(0f, raisedFirst.get(MIDLINE));
    }

    @Test
    void affinityFromSeveralSourcesIsSummedBeforeStepping() {
        List<EffectContribution> twoNodes = List.of(node(LOW_TECH, 5f), node(LOW_TECH, 5f));
        List<EffectContribution> oneSource = List.of(node(LOW_TECH, 10f));

        assertEquals(Map.of(LOW_TECH, 10f), AffinitySteps.totals(twoNodes));
        assertEquals(AffinitySteps.bonuses(AffinitySteps.totals(oneSource)), AffinitySteps.bonuses(AffinitySteps.totals(twoNodes)));
    }


    @Test
    void temporaryAffinityAndShipsWithoutAffinityAddNothing() {
        EffectContribution temporary = new EffectContribution("node", "node_", List.of(new SkillTypeEffect(LOW_TECH, 10f)), 30f, null, true, true);

        assertEquals(Map.of(), AffinitySteps.totals(List.of(temporary)));
        assertFalse(EffectTotals.of(List.of(temporary), 1f).contributions().stream()
                .anyMatch(contribution -> contribution.origin() instanceof AffinitySteps.Origin));
    }

    @Test
    void affinityItselfAppliesNoStatAndIsNeverNpcScaled() {
        for (SkillEffect affinity : AffinitySteps.affinities()) {
            assertNull(affinity.statMode(), affinity.name());
            assertFalse(NpcBonusScaling.isScalableBonus(affinity, 5f), affinity.name());
        }
    }
}
