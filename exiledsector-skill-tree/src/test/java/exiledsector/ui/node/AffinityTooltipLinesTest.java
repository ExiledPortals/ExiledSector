package exiledsector.ui.node;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.effectsource.SkillTreeEffectSource;
import exiledsector.i18n.StyledText;
import exiledsector.skills.AffinityScaling;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.NodeDescription;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.SocketedItemScaling;
import exiledsector.skills.TypeAffinity;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AffinityTooltipLinesTest {

    private static final HullSize HULL_SIZE = HullSize.CRUISER;

    @BeforeAll
    static void loadRealTree() throws Exception {
        RealSkillData.load();
    }

    @Test
    void aRootShowsTheShipsTotalAndTheBonusesItsAffinityCurrentlyGrants() {
        NodeDescription description = describe(root("root_low_tech").getType(), lowTechShip());
        float total = rootAffinity("root_low_tech");
        List<String> bonuses = steppedBonusLines(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, total);

        assertFalse(bonuses.isEmpty());
        assertEquals(List.of(lines("Current Low Tech Affinity: " + number(total), "Your Low Tech Affinity currently grants:", bonuses)),
                plain(description.effects()));
    }

    @Test
    void anotherRootShowsItsOwnAffinityTotalWithoutBonusesBelowAStep() {
        NodeDescription description = describe(root("root_high_tech").getType(), lowTechShip());

        assertEquals(List.of("Current High Tech Affinity: 0"), plain(description.effects()));
    }

    @Test
    void theSeparatedDetailsListWhatEveryStepOfTheAffinityGives() {
        NodeDescription description = describe(root("root_high_tech").getType(), new ShipSkillData());

        assertEquals(List.of(perStepBlock(SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT, "High Tech",
                List.of("flux capacity", "flux dissipation", "crew capacity"))), plain(description.details()));
    }

    @Test
    void anAffinityNodeShowsTheShipsTotalWhetherOrNotItIsAllocated() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root("root_midline"));
        SkillType midline = SkillTree.getType("midline_affinity");

        float rootTotal = rootAffinity("root_midline");

        assertEquals("Current Midline Affinity: " + number(rootTotal), firstLine(describe(midline, data)));
        ShipTrees.allocate(data, affinityNode(), midline, 0);
        NodeDescription allocated = describe(midline, data);

        assertEquals("Current Midline Affinity: " + number(rootTotal + TypeAffinity.of(midline).magnitude()), firstLine(allocated));
        assertEquals(List.of(perStepBlock(SpecialSkillEffect.MIDLINE_AFFINITY_FLAT, "Midline",
                List.of("flux capacity", "hull points", "armor", "flux dissipation", "cargo capacity"))), plain(allocated.details()));
    }

    @Test
    void hullItemsThatReadAnAffinityJoinItsCurrentAndPerStepLines() {
        List<EffectContribution> contributions = new ArrayList<>(contributions(lowTechShip()));
        contributions.add(hullItem(new SkillTypeEffect(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, 10f),
                new SkillTypeEffect(SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 1f),
                new SkillTypeEffect(SpecialSkillEffect.WEAPON_RANGE_PERCENT_PER_AFFINITY, 1f),
                new SkillTypeEffect(SpecialSkillEffect.ENERGY_WEAPON_DAMAGE_PERCENT_PER_HIGH_TECH_AFFINITY, 1f)));

        NodeDescription description = AffinityTooltipLines.forType(root("root_low_tech").getType(), contributions, HULL_SIZE);

        float total = rootAffinity("root_low_tech") + 10f;
        Map<SkillEffect, Float> totals = Map.of(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, total);
        List<String> ownBonuses = new ArrayList<>(steppedBonusLines(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, total));
        ownBonuses.add(scaledBonusLine(SpecialSkillEffect.ARMOR_PERCENT_PER_LOW_TECH_AFFINITY, 1f, totals));

        assertEquals(List.of(lines("Current Low Tech Affinity: " + number(total), "Your Low Tech Affinity currently grants:", ownBonuses),
                lines("Your total affinity currently grants:", List.of(scaledBonusLine(SpecialSkillEffect.WEAPON_RANGE_PERCENT_PER_AFFINITY, 1f, totals)))),
                plain(description.effects()));
        List<String> perStep = plain(description.details()).get(0).lines().toList();
        assertEquals(List.of("• 1% increased armor for every 10 Low Tech Affinity.", "• 1% increased weapon range for every 10 affinity."),
                perStep.subList(perStep.size() - 2, perStep.size()));
    }

    @Test
    void anEffectReadingTheHighestAffinityShowsOnlyOnTheRootOfTheHighestAffinity() {
        List<EffectContribution> contributions = new ArrayList<>(contributions(lowTechShip()));
        contributions.add(hullItem(new SkillTypeEffect(SpecialSkillEffect.MISSILE_HIT_RIFT_SERIES_CHANCE_PERCENT_PER_HIGHEST_AFFINITY, 1f)));
        String currentLine = plain(List.of(new DescriptionLine(OnHitSkillEffect.MISSILE_HIT_RIFT_SERIES_CHANCE_PERCENT.description(2f, HULL_SIZE),
                false))).get(0);
        String perStepLine = plain(List.of(new DescriptionLine(
                SpecialSkillEffect.MISSILE_HIT_RIFT_SERIES_CHANCE_PERCENT_PER_HIGHEST_AFFINITY.description(1f, HULL_SIZE), false))).get(0);

        NodeDescription lowTech = AffinityTooltipLines.forType(root("root_low_tech").getType(), contributions, HULL_SIZE);
        NodeDescription highTech = AffinityTooltipLines.forType(root("root_high_tech").getType(), contributions, HULL_SIZE);

        assertTrue(plain(lowTech.effects()).get(0).contains("Your Low Tech Affinity currently grants:"));
        assertTrue(joined(lowTech.effects()).contains(currentLine));
        assertTrue(plain(lowTech.details()).get(0).contains(perStepLine));
        assertFalse(joined(highTech.effects()).contains(currentLine));
        assertFalse(joined(highTech.details()).contains(perStepLine));
    }

    @Test
    void otherAffinityEffectsOnTheShipFollowThePerStepLines() {
        List<EffectContribution> contributions = new ArrayList<>(contributions(lowTechShip()));
        contributions.add(hullItem(new SkillTypeEffect(SpecialSkillEffect.HIGHEST_AFFINITY_FLAT_PER_S_MOD, 6f),
                new SkillTypeEffect(SpecialSkillEffect.LOWEST_AFFINITY_AS_HIGHEST, 1f),
                new SkillTypeEffect(FighterSkillEffect.STRIKECRAFT_GAIN_AFFINITY_BONUSES, 1f)));

        NodeDescription description = AffinityTooltipLines.forType(root("root_low_tech").getType(), contributions, HULL_SIZE);

        assertEquals("Current Low Tech Affinity: " + number(rootAffinity("root_low_tech") + 6f), firstLine(description));
        assertEquals("""
                Other affinity effects on this ship:
                • +6 to your highest affinity from s-mods.
                • Your lowest affinity counts as equal to your highest.
                • Strikecraft launched from this ship gain all of its non-logistics affinity bonuses.""",
                plain(description.details()).get(1));
    }

    private static float rootAffinity(String typeId) {
        return TypeAffinity.of(root(typeId).getType()).magnitude();
    }

    private static List<String> steppedBonusLines(SkillEffect affinity, float total) {
        List<String> bonusLines = new ArrayList<>();
        for (AffinitySteps.Step step : AffinitySteps.stepsFor(affinity)) {
            int stepsReached = AffinitySteps.stepsReached(total, step.size());
            if (stepsReached > 0) {
                bonusLines.add(bullet(step.effect().description(stepsReached * step.bonusPerStep(), HULL_SIZE)));
            }
        }
        return bonusLines;
    }

    private static String scaledBonusLine(SkillEffect perStepEffect, float magnitude, Map<SkillEffect, Float> totals) {
        AffinityScaling scaling = perStepEffect.affinityScaling();
        return bullet(scaling.target().description(scaling.stepsReached(totals) * magnitude, HULL_SIZE));
    }

    private static String perStepBlock(SkillEffect affinity, String affinityName, List<String> statNames) {
        List<AffinitySteps.Step> steps = AffinitySteps.stepsFor(affinity);
        assertEquals(statNames.size(), steps.size());
        List<String> perStepLines = new ArrayList<>();
        for (int index = 0; index < steps.size(); index++) {
            AffinitySteps.Step step = steps.get(index);
            perStepLines.add("• " + number(step.bonusPerStep()) + "% more " + statNames.get(index) + " for every " + step.size() + " "
                    + affinityName + " Affinity.");
        }
        return lines(affinityName + " Affinity grants:", perStepLines);
    }

    private static String lines(String firstLine, String secondLine, List<String> bullets) {
        return lines(firstLine + "\n" + secondLine, bullets);
    }

    private static String lines(String header, List<String> bullets) {
        List<String> allLines = new ArrayList<>();
        allLines.add(header);
        allLines.addAll(bullets);
        return String.join("\n", allLines);
    }

    private static String bullet(StyledText line) {
        return "• " + new DescriptionLine(line, false).plain();
    }

    private static String number(float value) {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.valueOf(value);
    }

    private static ShipSkillData lowTechShip() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root("root_low_tech"));
        return data;
    }

    private static NodeDescription describe(SkillType type, ShipSkillData data) {
        return AffinityTooltipLines.forType(type, contributions(data), HULL_SIZE);
    }

    private static List<EffectContribution> contributions(ShipSkillData data) {
        return SocketedItemScaling.withScaledItems(SkillTreeEffectSource.contributions(data, HULL_SIZE));
    }

    private static EffectContribution hullItem(SkillTypeEffect... effects) {
        return EffectContribution.scaledPermanent("hull item", "item_", List.of(effects));
    }

    private static String firstLine(NodeDescription description) {
        return plain(description.effects()).get(0).lines().findFirst().orElseThrow();
    }

    private static SkillNode affinityNode() {
        return SkillTree.getAllNodes().values().stream().filter(node -> "affinity".equals(node.getType().getId())).findFirst().orElseThrow();
    }

    private static SkillNode root(String typeId) {
        return SkillTree.getAllNodes().values().stream()
                .filter(node -> node.getType().getTier() == SkillTier.ROOT && typeId.equals(node.getType().getId())).findFirst().orElseThrow();
    }

    private static List<String> plain(List<DescriptionLine> lines) {
        return lines.stream().map(DescriptionLine::plain).toList();
    }

    private static String joined(List<DescriptionLine> lines) {
        return String.join("\n", plain(lines));
    }
}
