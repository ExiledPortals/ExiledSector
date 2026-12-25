package exiledsector.skills;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class NotableEffectScalingTest {

    private record Node(String nodeId, boolean notable) implements PlacedNode {

        @Override
        public String skillTypeId() {
            return "type";
        }
    }

    private static EffectContribution node(String nodeId, boolean notable, float hullPercent) {
        return EffectContribution.scaledPermanent(new Node(nodeId, notable), nodeId + "_",
                List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, hullPercent)));
    }

    private static EffectContribution boost(float percent) {
        return new EffectContribution("chart", "chart_", List.of(new SkillTypeEffect(SpecialSkillEffect.CHOSEN_NOTABLES_EFFECT_PERCENT, percent)),
                null, null, false, false);
    }

    private static float hullOf(List<EffectContribution> contributions, String nodeId) {
        return contributions.stream().filter(contribution -> contribution.origin() instanceof Node node && node.nodeId().equals(nodeId))
                .flatMap(contribution -> contribution.effects().stream()).filter(effect -> effect.effect() == DefenseSkillEffect.HULL_PERCENT)
                .map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);
    }

    @Test
    void withoutTheBoostTheContributionsAreReturnedUnchanged() {
        List<EffectContribution> contributions = List.of(node("a", true, 10f), node("b", false, 5f));

        assertSame(contributions, NotableEffectScaling.withScaledNotables(contributions));
    }

    @Test
    void theChosenNotablesGetTheBoostWhileOtherNotablesSmallNodesAndTheBoostItselfStayAsTheyAre() {
        int chosenCount = ((NotableEffectScaling) SpecialSkillEffect.CHOSEN_NOTABLES_EFFECT_PERCENT.backing()).notables();
        List<String> notableIds = new ArrayList<>();
        for (int index = 0; index < chosenCount + 2; index++) {
            notableIds.add("n" + index);
        }
        List<EffectContribution> contributions = new ArrayList<>();
        for (String nodeId : notableIds) {
            contributions.add(node(nodeId, true, 10f));
        }
        contributions.add(node("small", false, 4f));
        contributions.add(boost(100f));

        List<EffectContribution> scaled = NotableEffectScaling.withScaledNotables(contributions);

        long boosted = notableIds.stream().filter(nodeId -> hullOf(scaled, nodeId) == 20f).count();
        long untouched = notableIds.stream().filter(nodeId -> hullOf(scaled, nodeId) == 10f).count();
        assertEquals(chosenCount, boosted);
        assertEquals(2, untouched);
        assertEquals(4f, hullOf(scaled, "small"));
        assertEquals(100f, scaled.get(scaled.size() - 1).effects().get(0).magnitude());
    }

    @Test
    void theChosenNotablesStayTheSameForTheSameTreeAndAShipWithFewerNotablesBoostsThemAll() {
        List<EffectContribution> contributions = new ArrayList<>();
        for (String nodeId : List.of("n1", "n2", "n3", "n4", "n5", "n6")) {
            contributions.add(node(nodeId, true, 10f));
        }
        Set<String> chosen = NotableEffectScaling.chosenNotables(contributions, 3);

        assertEquals(3, chosen.size());
        List<EffectContribution> reordered = new ArrayList<>(contributions);
        Collections.reverse(reordered);
        assertEquals(chosen, NotableEffectScaling.chosenNotables(reordered, 3));
        List<EffectContribution> twoNotables = NotableEffectScaling.withScaledNotables(List.of(node("a", true, 10f), node("b", true, 6f), boost(50f)));
        assertEquals(15f, hullOf(twoNotables, "a"));
        assertEquals(9f, hullOf(twoNotables, "b"));
    }

    @Test
    void theBoostRaisesBonusesButLeavesDrawbacksCountsAndThresholdsAndCompoundsReductions() {
        assertEquals(20f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f), 2f), 1e-4f);
        assertEquals(-75f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("DAMAGE_TAKEN_WITHOUT_PHASE_CLOAK_MULT"), -50f), 2f), 1e-4f);
        assertEquals(-50f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("FIGHTER_BAYS_MULT"), -50f), 2f), 1e-4f);
        assertEquals(1f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("SYSTEM_CHARGES_FLAT"), 1f), 2f), 1e-4f);
        assertEquals(800f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("WEAPON_RANGE_THRESHOLD_FLAT"), 800f), 2f), 1e-4f);
    }

    @Test
    void perDModPerBayAndPerVentEffectsGetTheBoostLikeTheirPlainStatsButCampaignOnesStayAsWritten() {
        assertEquals(4f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("WEAPON_DAMAGE_MULT_PER_DMOD"), 2f), 2f), 1e-4f);
        assertEquals(4f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("WEAPON_RATE_OF_FIRE_PERCENT_PER_DMOD"), 2f), 2f), 1e-4f);
        assertEquals(60f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("MISSILE_WEAPON_AMMO_PERCENT_PER_FIGHTER_BAY"), 30f), 2f), 1e-4f);
        assertEquals(4f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("FLUX_DISSIPATION_PER_FLUX_VENT_FLAT"), 2f), 2f), 1e-4f);
        assertEquals(50f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("CARGO_CAPACITY_PER_FIGHTER_BAY"), 50f), 2f), 1e-4f);
        assertEquals(-20f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("MIN_CREW_PERCENT_PER_FIGHTER_BAY"), -20f), 2f), 1e-4f);
        assertEquals(-3f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(SkillEffect.byName("FUEL_AND_SUPPLY_USE_MULT_PER_DMOD"), -3f), 2f), 1e-4f);
    }

    @Test
    void notablesWithNothingTheBoostCanRaiseAreNeverChosen() {
        List<EffectContribution> contributions = new ArrayList<>();
        for (String nodeId : List.of("listener1", "listener2", "listener3", "listener4")) {
            contributions.add(EffectContribution.scaledPermanent(new Node(nodeId, true), nodeId + "_",
                    List.of(new SkillTypeEffect(DefenseSkillEffect.MISSILE_EJECTION_CHANCE_PERCENT, 30f))));
        }
        contributions.add(node("stat", true, 10f));

        assertEquals(Set.of("stat"), NotableEffectScaling.chosenNotables(contributions, 3));
    }

    @Test
    void theBoostLeavesProcAndListenerMagnitudesAlone() {
        SkillEffect listenerEffect = DefenseSkillEffect.MISSILE_EJECTION_CHANCE_PERCENT;

        assertNull(listenerEffect.statMode());
        assertEquals(30f, NotableEffectScaling.scaledMagnitude(new SkillTypeEffect(listenerEffect, 30f), 2f), 1e-4f);
    }
}
