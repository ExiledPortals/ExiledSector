package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.SkillTreeBonusSummary.Summary;
import exiledsector.skills.integration.IntegratedEffects;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTreeBonusSummaryTest {

    private ShipSkillData data;

    @BeforeEach
    void setUp() {
        SkillNode root = register("root_1", type("root", "Low Tech", SkillTier.ROOT)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f))).build());
        data = new ShipSkillData();
        StartingRoots.choose(data, root);
    }

    private static SkillNode register(String id, SkillType type) {
        return node(id, registered(type));
    }

    private static SkillType small(String id, SkillTypeEffect... effects) {
        return type(id, id, SkillTier.SMALL).effects(List.of(effects)).build();
    }

    private void allocate(String nodeId, SkillType type) {
        ShipTrees.allocate(data, register(nodeId, type), 0);
    }

    private Summary summary(HullSize hullSize) {
        return SkillTreeBonusSummary.of(data, hullSize, 1f, 0, StatBaseline.NONE, DiminishingReturns.OFF);
    }

    private static List<String> texts(Summary summary) {
        return summary.bonuses().stream().map(DescriptionLine::plain).toList();
    }

    @Test
    void percentBonusesFromSeveralNodesAndTheRootAddUp() {
        SkillType hull = small("hull", new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 5f));
        allocate("hull_1", hull);
        allocate("hull_2", hull);

        Summary summary = summary(HullSize.CRUISER);

        assertEquals(List.of(DefenseSkillEffect.HULL_PERCENT.description(20f).plain()), texts(summary));
    }

    @Test
    void multipliersFromSeveralNodesCompoundLikeTheyApply() {
        SkillType flux = small("flux", new SkillTypeEffect(FluxSkillEffect.FLUX_CAPACITY_MULT, 2f));
        allocate("flux_1", flux);
        allocate("flux_2", flux);

        Summary summary = summary(HullSize.CRUISER);

        assertTrue(texts(summary).contains(FluxSkillEffect.FLUX_CAPACITY_MULT.description(4.04f).plain()), texts(summary).toString());
    }

    @Test
    void multipliersThatCancelOutLeaveNoLine() {
        allocate("more_1", small("more", new SkillTypeEffect(FluxSkillEffect.FLUX_CAPACITY_MULT, 25f)));
        allocate("less_1", small("less", new SkillTypeEffect(FluxSkillEffect.FLUX_CAPACITY_MULT, -20f)));

        Summary summary = summary(HullSize.CRUISER);

        assertTrue(texts(summary).stream().noneMatch(text -> text.contains("flux capacity")), texts(summary).toString());
    }

    @Test
    void lessMultipliersCompoundInsteadOfReachingOneHundredPercentLess() {
        SkillType flux = small("flux", new SkillTypeEffect(FluxSkillEffect.FLUX_CAPACITY_MULT, -60f));
        allocate("flux_1", flux);
        allocate("flux_2", flux);

        Summary summary = summary(HullSize.CRUISER);

        assertTrue(texts(summary).contains(FluxSkillEffect.FLUX_CAPACITY_MULT.description(-84f).plain()), texts(summary).toString());
    }

    @Test
    void damageTakenReductionsPastTheCapAreSummarisedAtTheCap() {
        allocate("emp_1", small("emp_percent", new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT, -50f)));
        allocate("emp_2", small("emp_mult", new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, -70f)));
        SkillType energy = small("energy", new SkillTypeEffect(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT, -50f));
        allocate("energy_1", energy);
        allocate("energy_2", energy);

        List<String> texts = texts(summary(HullSize.CRUISER));

        assertTrue(texts.contains(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT.description(-70f).plain()), texts.toString());
        assertTrue(texts.contains(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT.description(-33.33f).plain()), texts.toString());
        assertTrue(texts.contains(DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT.description(-DamageTakenCaps.MAX_REDUCTION_PERCENT).plain()),
                texts.toString());
        assertEquals(4, texts.size(), texts.toString());
    }

    @Test
    void damageTakenReductionsUnderTheCapAreSummarisedAsUsual() {
        allocate("emp_1", small("emp_percent", new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT, -20f)));
        allocate("emp_2", small("emp_mult", new SkillTypeEffect(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, -20f)));

        List<String> texts = texts(summary(HullSize.CRUISER));

        assertTrue(texts.contains(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT.description(-20f).plain()), texts.toString());
        assertTrue(texts.contains(DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT.description(-20f).plain()), texts.toString());
    }

    @Test
    void hullSizeEffectsUseTheShipsHullSize() {
        allocate("armor_1", type("armor", "Armor", SkillTier.SMALL)
                .hullSizeEffects(List.of(new HullSizeSkillEffect(DefenseSkillEffect.ARMOR_FLAT, 30f, 50f, 100f, 125f))).build());

        Summary summary = summary(HullSize.DESTROYER);

        assertTrue(texts(summary).contains(DefenseSkillEffect.ARMOR_FLAT.description(50f).plain()), texts(summary).toString());
    }

    @Test
    void temporaryEffectsAreListedSeparatelyWithTheirDuration() {
        allocate("temp_1", type("temp", "Temp", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 30f)))
                .temporaryAfterDeploymentSeconds(60f).build());

        Summary summary = summary(HullSize.CRUISER);

        assertEquals(List.of(DefenseSkillEffect.HULL_PERCENT.description(10f).plain(),
                "For the first 60 seconds after deployment: " + DefenseSkillEffect.HULL_PERCENT.description(30f).plain()), texts(summary));
    }

    @Test
    void theRootIsReportedSeparatelyFromTheNodeCountAndNotablesAreListed() {
        allocate("hull_1", small("hull", new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 5f)));
        SkillType notable = type("heavyarmor", "Heavy Armor", SkillTier.NOTABLE).build();
        SkillType keystone = type("rangefinder", "Ballistic Rangefinder", SkillTier.KEYSTONE).build();
        allocate("heavy_armor_1", notable);
        allocate("rangefinder_1", keystone);

        Summary summary = summary(HullSize.CRUISER);

        assertEquals("Low Tech", summary.root().getDisplayName());
        assertEquals(3, summary.nodeCount());
        assertEquals(List.of("Heavy Armor", "Ballistic Rangefinder"),
                summary.notables().stream().map(listed -> listed.type().getDisplayName()).toList());
    }

    @Test
    void repeatedNotablesAreCountedOnceWithIntegratedCopiesListedApart() {
        SkillType notable = type("heavyarmor", "Heavy Armor", SkillTier.NOTABLE)
                .integratedEffects(new IntegratedEffects(List.of(new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 20f)), List.of(), List.of())).build();
        allocate("heavy_armor_1", notable);
        allocate("heavy_armor_2", notable);
        allocate("heavy_armor_3", notable);
        data.integrate("heavy_armor_3");

        Summary summary = summary(HullSize.CRUISER);

        assertEquals(List.of(new SkillTreeBonusSummary.NotableCount(notable, 2, false), new SkillTreeBonusSummary.NotableCount(notable, 1, true)),
                summary.notables());
    }

    @Test
    void aChoiceNodeContributesItsChosenOption() {
        SkillType hullOption = small("hull_option", new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 2f));
        SkillTree.registerType(hullOption);
        SkillNode choice = register("optional_1", type("optional", "Optional", SkillTier.SMALL)
                .choiceOptionIds(List.of("hull_option")).build());
        ShipTrees.selectOption(data, choice, hullOption, 0);

        Summary summary = summary(HullSize.CRUISER);

        assertEquals(List.of(DefenseSkillEffect.HULL_PERCENT.description(12f).plain()), texts(summary));
    }

    @Test
    void npcBuildsLeaveOutEffectsThatNeverApplyToNpcShips() {
        allocate("bulkheads_1", small("reinforcedhull",
                new SkillTypeEffect(DefenseSkillEffect.SHIP_RECOVERY_CHANCE_BONUS, 1000f)));
        data.markNpcBuild();

        Summary summary = summary(HullSize.CRUISER);

        assertEquals(List.of(DefenseSkillEffect.HULL_PERCENT.description(10f).plain()), texts(summary));
    }

    @Test
    void theLevelIsReported() {
        data.incrementLevel();
        data.incrementLevel();

        assertEquals(2, summary(HullSize.FRIGATE).level());
    }
}
