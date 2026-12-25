package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.DamageTakenCaps;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeBonusSummary;
import exiledsector.skills.SkillType;
import exiledsector.skills.StatBaseline;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BinaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AppliedAndShownTotalsTest {

    private static final float TEMPORARY_SECONDS = 60f;
    private static final String TEMPORARY_PREFIX = "For the first 60 seconds after deployment: ";
    private static final float TOLERANCE = 0.001f;

    private ShipSkillData shipData;
    private int nodeCount;

    @BeforeEach
    void setUp() {
        SkillNode root = register(new SkillType.Builder("root", "Low Tech", "a.png", SkillTier.ROOT)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f))).build());
        shipData = new ShipSkillData();
        StartingRoots.choose(shipData, root);
    }

    @Test
    void cappedDamageTakenReductionsAreAppliedAndShownAtTheCap() {
        allocate(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT, -50f);
        allocate(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT, -50f);
        allocate(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT, -50f);
        allocate(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, -70f);

        Map<SkillEffect, Float> applied = appliedPermanentTotals(ResolvedTrees.of(shipData, HullSize.CRUISER));

        assertEquals(-DamageTakenCaps.MAX_REDUCTION_PERCENT, applied.get(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT), TOLERANCE);
        assertEquals(-70f, applied.get(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT), TOLERANCE);
        assertEquals(-100f / 3f, applied.get(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT), TOLERANCE);
        assertShownTotalsMatchApplied(HullSize.CRUISER, 1f);
    }

    @Test
    void temporaryReductionsStayOutOfTheCapWhenAppliedAndShown() {
        allocate(DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT, -50f);
        allocate(DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT, -50f);
        allocateTemporary(DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT, -30f);

        ResolvedTree resolvedTree = ResolvedTrees.of(shipData, HullSize.CRUISER);

        assertEquals(-DamageTakenCaps.MAX_REDUCTION_PERCENT,
                appliedPermanentTotals(resolvedTree).get(DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT), TOLERANCE);
        assertEquals(-30f, appliedTemporaryTotals(resolvedTree).get(DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT), TOLERANCE);
        assertShownTotalsMatchApplied(HullSize.CRUISER, 1f);
    }

    @Test
    void lessMultipliersCompoundWhenAppliedAndShown() {
        allocate(FluxSkillEffect.FLUX_CAPACITY_MULT, -75f);
        allocate(FluxSkillEffect.FLUX_CAPACITY_MULT, -50f);

        assertEquals(-87.5f, appliedPermanentTotals(ResolvedTrees.of(shipData, HullSize.CRUISER)).get(FluxSkillEffect.FLUX_CAPACITY_MULT),
                TOLERANCE);
        assertShownTotalsMatchApplied(HullSize.CRUISER, 1f);
    }

    @Test
    void perDModMultipliersCompoundIntoOnePooledMultiplierWhenAppliedAndShown() {
        allocate(DefenseSkillEffect.ARMOR_DAMAGE_TAKEN_MULT_PER_DMOD, -5f);
        allocate(DefenseSkillEffect.ARMOR_DAMAGE_TAKEN_MULT_PER_DMOD, -5f);
        allocate(WeaponSkillEffect.WEAPON_DAMAGE_MULT_PER_DMOD, 4f);
        allocate(WeaponSkillEffect.WEAPON_DAMAGE_MULT_PER_DMOD, 6f);

        Map<String, Float> pooled = magnitudesByModId(ResolvedTrees.of(shipData, HullSize.CRUISER));

        assertEquals(-9.75f, pooled.get(ResolvedTree.MULTIPLIER_MOD_ID_PREFIX + "ARMOR_DAMAGE_TAKEN_MULT_PER_DMOD"), TOLERANCE);
        assertEquals(10.24f, pooled.get(ResolvedTree.MULTIPLIER_MOD_ID_PREFIX + "WEAPON_DAMAGE_MULT_PER_DMOD"), TOLERANCE);
        assertShownTotalsMatchApplied(HullSize.CRUISER, 1f);
    }

    @ParameterizedTest
    @CsvSource({
            "ESCORT_SHIELD_AND_ARMOR_DAMAGE_TAKEN_MULT, -10, -19",
            "TERMINAL_DESCENT_HULL_DAMAGE_TAKEN_MULT, -10, -19",
            "ALLY_ARMOR_DAMAGE_TAKEN_MULT_PER_DMOD, 10, 19",
            "HULL_DAMAGE_TAKEN_MULT_PER_CREW_LOST, 10, 19",
            "AURA_ARMOR_DAMAGE_TAKEN_MULT, 10, 19",
            "AURA_HULL_DAMAGE_TAKEN_MULT, 10, 19"
    })
    void listenerBackedLessEffectsApplyTheirCompoundedTotalAsOnePooledValue(String effectName, float magnitude, float compounded) {
        allocate(SkillEffect.byName(effectName), magnitude);
        allocate(SkillEffect.byName(effectName), magnitude);

        Map<String, Float> pooled = magnitudesByModId(ResolvedTrees.of(shipData, HullSize.CRUISER));

        assertEquals(compounded, pooled.get(ResolvedTree.MULTIPLIER_MOD_ID_PREFIX + effectName), TOLERANCE);
        assertShownTotalsMatchApplied(HullSize.CRUISER, 1f);
    }

    @Test
    void temporaryMultipliersCompoundWhenAppliedAndShown() {
        allocateTemporary(FluxSkillEffect.FLUX_CAPACITY_MULT, 10f);
        allocateTemporary(FluxSkillEffect.FLUX_CAPACITY_MULT, 10f);

        assertEquals(21f, appliedTemporaryTotals(ResolvedTrees.of(shipData, HullSize.CRUISER)).get(FluxSkillEffect.FLUX_CAPACITY_MULT),
                TOLERANCE);
        assertShownTotalsMatchApplied(HullSize.CRUISER, 1f);
    }

    @Test
    void npcBonusScalingIsAppliedAndShownTheSameWayIncludingTheCap() {
        allocate(DefenseSkillEffect.ARMOR_PERCENT, 30f);
        allocate(DefenseSkillEffect.ARMOR_PERCENT, -10f);
        allocate(DefenseSkillEffect.HULL_MULT, 10f);
        allocate(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT, -30f);
        allocate(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT, -30f);
        allocate(DefenseSkillEffect.FRAGMENTATION_DAMAGE_TAKEN_PERCENT, -20f);

        Map<SkillEffect, Float> applied = appliedPermanentTotals(ResolvedTrees.of(shipData, HullSize.CRUISER, 3f));

        assertEquals(30f, applied.get(DefenseSkillEffect.HULL_PERCENT), TOLERANCE);
        assertEquals(80f, applied.get(DefenseSkillEffect.ARMOR_PERCENT), TOLERANCE);
        assertEquals(30f, applied.get(DefenseSkillEffect.HULL_MULT), TOLERANCE);
        assertEquals(-DamageTakenCaps.MAX_REDUCTION_PERCENT, applied.get(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT), TOLERANCE);
        assertShownTotalsMatchApplied(HullSize.CRUISER, 3f);
    }

    private void assertShownTotalsMatchApplied(HullSize hullSize, float bonusScale) {
        ResolvedTree resolvedTree = ResolvedTrees.of(shipData, hullSize, bonusScale);
        List<String> expected = new ArrayList<>();
        appliedPermanentTotals(resolvedTree).forEach((effect, total) -> addExpectedLine(expected, "", effect, total));
        appliedTemporaryTotals(resolvedTree).forEach((effect, total) -> addExpectedLine(expected, TEMPORARY_PREFIX, effect, total));
        List<String> shown = new ArrayList<>(SkillTreeBonusSummary.of(shipData, hullSize, bonusScale, 0, StatBaseline.NONE, DiminishingReturns.OFF).bonuses().stream()
                .map(DescriptionLine::plain).toList());
        Collections.sort(expected);
        Collections.sort(shown);
        assertEquals(expected, shown);
    }

    private static void addExpectedLine(List<String> expected, String prefix, SkillEffect effect, float total) {
        float shownTotal = Math.round(total * 100f) / 100f;
        if (!effect.isPooled() || shownTotal != 0f) {
            expected.add(prefix + effect.description(shownTotal).plain());
        }
    }

    private static Map<SkillEffect, Float> appliedPermanentTotals(ResolvedTree resolvedTree) {
        Set<ResolvedTree.EffectEntry> temporaryEntries = temporaryEntries(resolvedTree);
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.EffectEntry effectEntry && !temporaryEntries.contains(effectEntry)) {
                assertFalse(effectEntry.effect().isPooled() && totals.containsKey(effectEntry.effect()),
                        "multipliers should be pooled into one entry: " + effectEntry.effect().name());
                totals.merge(effectEntry.effect(), effectEntry.magnitude(), Float::sum);
            }
        }
        return totals;
    }

    private static Map<SkillEffect, Float> appliedTemporaryTotals(ResolvedTree resolvedTree) {
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        for (ResolvedTree.TemporaryNode temporaryNode : resolvedTree.temporaryNodes()) {
            assertEquals(TEMPORARY_SECONDS, temporaryNode.durationSeconds(), TOLERANCE);
            for (ResolvedTree.EffectEntry effectEntry : temporaryNode.effects()) {
                totals.merge(effectEntry.effect(), effectEntry.magnitude(), temporaryMerge(effectEntry.effect()));
            }
        }
        return totals;
    }

    private static BinaryOperator<Float> temporaryMerge(SkillEffect effect) {
        if (effect.isMultiplicative()) {
            return (first, second) -> ((1f + first / 100f) * (1f + second / 100f) - 1f) * 100f;
        }
        return effect.combinesAsReduction() ? (first, second) -> (1f - (1f - first / 100f) * (1f - second / 100f)) * 100f : Float::sum;
    }

    private static Set<ResolvedTree.EffectEntry> temporaryEntries(ResolvedTree resolvedTree) {
        Set<ResolvedTree.EffectEntry> temporaryEntries = Collections.newSetFromMap(new IdentityHashMap<>());
        resolvedTree.temporaryNodes().forEach(temporaryNode -> temporaryEntries.addAll(temporaryNode.effects()));
        return temporaryEntries;
    }

    private static Map<String, Float> magnitudesByModId(ResolvedTree resolvedTree) {
        Map<String, Float> magnitudes = new LinkedHashMap<>();
        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.EffectEntry effectEntry) {
                magnitudes.put(effectEntry.modId(), effectEntry.magnitude());
            }
        }
        return magnitudes;
    }

    private void allocate(SkillEffect effect, float magnitude) {
        allocate(new SkillType.Builder("type_" + nodeCount, "Type", "a.png", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(effect, magnitude))).build());
    }

    private void allocateTemporary(SkillEffect effect, float magnitude) {
        allocate(new SkillType.Builder("type_" + nodeCount, "Type", "a.png", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(effect, magnitude))).temporaryAfterDeploymentSeconds(TEMPORARY_SECONDS).build());
    }

    private void allocate(SkillType type) {
        ShipTrees.allocate(shipData, register(type), 0);
    }

    private SkillNode register(SkillType type) {
        nodeCount++;
        SkillTree.registerType(type);
        SkillNode node = new SkillNode("node_" + nodeCount, type, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of());
        SkillTree.register(node);
        return node;
    }
}
