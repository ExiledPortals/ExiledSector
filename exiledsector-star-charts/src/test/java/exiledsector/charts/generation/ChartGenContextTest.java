package exiledsector.charts.generation;

import exiledsector.TestCsv;
import exiledsector.charts.ChartTables;
import exiledsector.charts.StarChartSettings;
import exiledsector.charts.content.ChartContentPlan.FleetRole;
import exiledsector.charts.content.ChartContentPlan.PlannedFleet;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.i18n.StyledText;
import exiledsector.charts.content.ChartContentPlan;
import exiledsector.charts.content.ChartBossType;
import exiledsector.charts.content.ChartContentPlanner;
import exiledsector.charts.content.TestPlans;
import exiledsector.charts.content.ChartFactions;
import exiledsector.charts.content.ChartFleetSpread;
import exiledsector.charts.content.ChartPoi;
import exiledsector.charts.content.ChartPois;
import exiledsector.charts.effect.ChartBattleRules;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.effect.ChartFleetStat;
import exiledsector.charts.effect.ChartPrefixRewards;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.charts.loot.ChartLootTotals;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.ItemData;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.ItemTraits;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.starchart.StarChart;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.loot.DropType;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class ChartGenContextTest {

    private static final ChartTier BASE = ChartTier.fallback(8);
    private static final float TOLERANCE = 0.001f;

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
        ChartTables.loadShipped();
    }

    @Test
    void anomalyLinesReadAsFlagsRoundedCountsAndPercents() {
        ChartModifier raised = ChartModifier.CHART_ANOMALOUS_DEBRIS_REMNANT_SHIP_SHARE;
        ChartModifier lowered = ChartModifier.CHART_ANOMALOUS_DEBRIS_THREAT_SHIP_SHARE;
        ChartModifier halfway = ChartModifier.CHART_ANOMALOUS_DEBRIS_DWELLER_SHIP_SHARE;
        ChartModifier belowHalf = ChartModifier.CHART_ANOMALOUS_DEBRIS_FLEET_SIZE_PERCENT;
        ChartModifier missing = ChartModifier.CHART_ANOMALOUS_DEBRIS_CORRUPTED_FLEET_SIZE_PERCENT;
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(raised, 0.2f), new AppliedEffect(lowered, -3f),
                new AppliedEffect(halfway, 2.5f), new AppliedEffect(belowHalf, 2.4f)));

        assertEquals(-3f, context.anomalyPercent(lowered), TOLERANCE);
        assertEquals(context.anomalyPercent(halfway.anomalyTuningKey()), context.anomalyPercent(halfway), TOLERANCE);
        assertTrue(context.anomalyOn(raised));
        assertFalse(context.anomalyOn(lowered));
        assertFalse(context.anomalyOn(missing));
        assertEquals(0, context.anomalyCount(raised));
        assertEquals(0, context.anomalyCount(lowered));
        assertEquals(3, context.anomalyCount(halfway));
        assertEquals(2, context.anomalyCount(belowHalf));
        assertEquals(0, context.anomalyCount(missing));
        assertEquals(3, context.anomalyCount(halfway.anomalyTuningKey()));
        assertTrue(context.anomalyOn(raised.anomalyTuningKey()));
        assertFalse(ChartGenContext.none().anomalyOn(raised));
        assertEquals(0, ChartGenContext.none().anomalyCount(halfway));
    }

    static Stream<Arguments> anomalyTuningLines() {
        return Stream.of(
                arguments(ChartModifier.CHART_BREACH_GROWTH_PERCENT, List.of(40f)),
                arguments(ChartModifier.CHART_BREACH_CACHE_PERCENT, List.of(50f)),
                arguments(ChartModifier.CHART_BREACH_CACHE_ITEM_PERCENT, List.of(25f)),
                arguments(ChartModifier.CHART_ANOMALOUS_DEBRIS_CRAFTING_ITEM_QUANTITY_PERCENT, List.of(50f)),
                arguments(ChartModifier.CHART_STORM_STRIKE_FREQUENCY_PERCENT, List.of(100f)),
                arguments(ChartModifier.CHART_STORM_FRONT_SIZE_PERCENT, List.of(50f)),
                arguments(ChartModifier.CHART_EXTRA_EXCAVATION_SITES, List.of(2f, 1f)),
                arguments(ChartModifier.CHART_EXTRA_ANOMALOUS_DEBRIS, List.of(2f, 1f)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("anomalyTuningLines")
    void eachAnomalyTuningLineAddsUpUnderItsAnomalysKey(ChartModifier line, List<Float> magnitudes) {
        ChartGenContext context = ChartGenContext.of(magnitudes.stream().map(magnitude -> new AppliedEffect(line, magnitude)).toList());
        float total = magnitudes.stream().reduce(0f, Float::sum);

        assertEquals(total, context.anomalyPercent(line.anomalyTuningKey()), TOLERANCE);
        assertEquals(1f + total / 100f, context.anomalyMult(line.anomalyTuningKey()), TOLERANCE);
        assertEquals(Math.round(total), context.anomalyCount(line));
        assertEquals(1f, ChartGenContext.none().anomalyMult(line.anomalyTuningKey()), TOLERANCE);
    }

    private static ChartGenContext with(ChartModifier effect, float value) {
        return ChartGenContext.of(List.of(new AppliedEffect(effect, value)));
    }

    @Test
    void noModifiersLeaveTheTierAlone() {
        assertSame(BASE, ChartGenContext.none().adjust(BASE));
        assertSame(ChartGenContext.none(), ChartGenContext.from(null));
        assertEquals(1f, ChartGenContext.none().sensorRangeMult());
        assertEquals(0, ChartGenContext.none().extraPois());
    }

    @Test
    void aChartsModifiersAreReadDeterministicallyWithTheirTierValues() {
        StarChart chart = StarChartFixtures.fullChart(StarChartFixtures.TEST_GATED, 5L, 12);
        ChartGenContext first = ChartGenContext.from(chart);
        ChartGenContext second = ChartGenContext.from(StarChartFixtures.fullChart(StarChartFixtures.TEST_GATED, 5L, 12));

        assertEquals(first.adjust(BASE), second.adjust(BASE));
        assertEquals(BASE.officerLevelBonus() + 2, first.adjust(BASE).officerLevelBonus());
        assertTrue(chart.implicits().isEmpty(), "charts no longer roll a faction implicit; the atlas node decides the faction");
        assertEquals(first.factionId(), second.factionId());
        assertEquals(BASE.bossSize() + 700f, first.adjust(BASE).bossSize(), TOLERANCE, "boss size modifiers add percentage points");
    }

    @Test
    void eachDifficultyEffectChangesTheFleets() {
        assertEquals(BASE.fleetSize() + 50f, with(ChartModifier.CHART_FLEET_SIZE_PERCENT, 50f).adjust(BASE).fleetSize(), TOLERANCE);
        ChartTier moreRolled = with(ChartModifier.CHART_BASE_FLEETS, 2f).adjust(BASE);
        assertEquals(BASE.fleetsMin() + 2, moreRolled.fleetsMin());
        assertEquals(BASE.fleetsMax() + 2, moreRolled.fleetsMax());
        assertEquals(BASE.fleetSize(), moreRolled.fleetSize(), TOLERANCE, "extra fleets are full size, not a thinner split");
        ChartGenContext crowded = with(ChartModifier.CHART_EXTRA_FLEETS, 2f);
        assertEquals(BASE, crowded.adjust(BASE), "crowded fleets are added after the soft limit, not to the roll");
        assertEquals(2, crowded.extraFleets());
        assertEquals(BASE.officerLevelBonus() + 1, with(ChartModifier.CHART_OFFICER_LEVEL_BONUS, 1f).adjust(BASE).officerLevelBonus());
        assertEquals(BASE.officerCountBonus() + 2, with(ChartModifier.CHART_EXTRA_OFFICERS, 2f).adjust(BASE).officerCountBonus());
        assertEquals(BASE.bossSize() + 40f, with(ChartModifier.CHART_BOSS_SIZE_PERCENT, 40f).adjust(BASE).bossSize(), TOLERANCE);
        ChartTier noBoss = new ChartTier(BASE.tier(), BASE.fleetSize(), BASE.fleetsMin(), BASE.fleetsMax(), BASE.officerLevelBonus(),
                BASE.officerCountBonus(), BASE.fleetQuality(), BASE.levelMin(), BASE.levelMax(), BASE.cacheBudget(), BASE.domainBudget(),
                BASE.stationBudget(), BASE.derelictBudget(), false, 0f);
        assertEquals(0f, with(ChartModifier.CHART_BOSS_SIZE_PERCENT, 40f).adjust(noBoss).bossSize(), TOLERANCE,
                "a tier switched off from having a boss stays without one");
        assertEquals(BASE.fleetQuality() + 20f, with(ChartModifier.CHART_FLEET_QUALITY_PERCENT, 20f).adjust(BASE).fleetQuality(), TOLERANCE);
        assertEquals(BASE.fleetSize(), with(ChartModifier.CHART_FLEET_QUALITY_PERCENT, 20f).adjust(BASE).fleetSize(), TOLERANCE,
                "fleet quality and fleet size are separate");
        assertEquals(poiBudget(BASE), poiBudget(with(ChartModifier.CHART_FLEET_SIZE_PERCENT, 50f).adjust(BASE)), TOLERANCE);
    }

    @Test
    void theBossStarChartLineAddsToTheOtherStarChartLinesForBossesOnly() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_BOSS_STAR_CHART_PERCENT, 20f),
                new AppliedEffect(ChartModifier.CHART_STAR_CHART_PERCENT, 30f)));

        assertEquals(1.5f, context.bossStarChartMult(0f), TOLERANCE);
        assertEquals(1.3f, context.dropMult(DropType.STAR_CHART), TOLERANCE);
        assertEquals(1f, ChartGenContext.none().bossStarChartMult(0f), TOLERANCE);
    }

    @Test
    void eachLootEffectChangesTheLoot() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_POI_BUDGET_PERCENT, 30f),
                new AppliedEffect(ChartModifier.CHART_QUANTITY_PERCENT, 10f),
                new AppliedEffect(ChartModifier.CHART_EXTRA_POIS, 3f), new AppliedEffect(ChartModifier.CHART_ITEM_PERCENT, 50f)));

        assertEquals(poiBudget(BASE) * 1.3f, poiBudget(context.adjust(BASE)), TOLERANCE, "quantity does not raise the site budgets");
        assertEquals(1.1f, context.dropMult(DropType.FEEDSTOCK), TOLERANCE);
        assertEquals(3, context.extraPois());
        assertEquals(1.6f, context.dropMult(DropType.BRIDGE), TOLERANCE);
        assertEquals(1.6f, context.dropMult(DropType.SUBROUTINE), TOLERANCE, "the hull item line reaches subroutines");
        assertEquals(1.6f, context.dropMult(DropType.DOCTRINE_ARCHIVE), TOLERANCE, "the hull item line reaches Doctrine Archives");
        assertEquals(1.1f, context.dropMult(DropType.STAR_CHART), TOLERANCE, "the hull item line leaves Star Charts out");
        assertEquals(BASE.fleetSize(), context.adjust(BASE).fleetSize(), TOLERANCE);
        assertEquals(0.7f, with(ChartModifier.CHART_SENSOR_RANGE_PERCENT, -30f).sensorRangeMult(), TOLERANCE);
        assertEquals(ChartGenContext.MIN_SENSOR_RANGE_MULT, with(ChartModifier.CHART_SENSOR_RANGE_PERCENT, -400f).sensorRangeMult(), TOLERANCE);
        assertTrue(context.describe().contains("site budgets cache x1.30"), context.describe());
    }

    private static float poiBudget(ChartTier tier) {
        float budget = 0f;
        for (ChartPoi.Kind kind : ChartPoi.Kind.values()) {
            budget += tier.siteBudget(kind);
        }
        return budget;
    }

    private static ChartContentPlan plan(ChartGenContext context, long seed) {
        return plan(context, seed, 8);
    }

    private static ChartContentPlan plan(ChartGenContext context, long seed, int tier) {
        return ChartContentPlanner.plan(seed, ChartTiers.forTier(tier), ChartPois.all(), ChartFactions.all(), faction -> true, context, StarChartSettings.DEFAULT_FLEET_LIMIT, null);
    }

    @Test
    void theHooksShapeTheContentPlanTheSameWayEveryTime() {
        long seed = 4242L;
        ChartContentPlan base = plan(ChartGenContext.none(), seed);
        ChartGenContext harder = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_FLEET_SIZE_PERCENT, 60f),
                new AppliedEffect(ChartModifier.CHART_EXTRA_FLEETS, 2f), new AppliedEffect(ChartModifier.CHART_OFFICER_LEVEL_BONUS, 2f)));
        ChartGenContext richer = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_EXTRA_POIS, 3f),
                new AppliedEffect(ChartModifier.CHART_POI_BUDGET_PERCENT, 50f)));

        assertEquals(plan(harder, seed), plan(harder, seed));
        assertEquals(plan(richer, seed), plan(richer, seed));
        assertEquals(base, ChartContentPlanner.plan(seed, ChartTiers.forTier(8), ChartPois.all(), ChartFactions.all(), faction -> true, ChartGenContext.none(), StarChartSettings.DEFAULT_FLEET_LIMIT, null));
        ChartContentPlan harderPlan = plan(harder, seed);
        float basePoints = TestPlans.fleetPoints(base, FleetRole.GUARD) + TestPlans.fleetPoints(base, FleetRole.PATROL);
        float harderPoints = TestPlans.fleetPoints(harderPlan, FleetRole.GUARD) + TestPlans.fleetPoints(harderPlan, FleetRole.PATROL);
        assertTrue(harderPoints > basePoints, basePoints + " -> " + harderPoints);
        assertTrue(TestPlans.count(harderPlan, FleetRole.GUARD) + TestPlans.count(harderPlan, FleetRole.PATROL)
                > TestPlans.count(base, FleetRole.GUARD) + TestPlans.count(base, FleetRole.PATROL));
        assertTrue(harderPlan.fleets().stream().allMatch(fleet -> fleet.strength().officerLevelBonus() >= 2));
        ChartContentPlan richerPlan = plan(richer, seed);
        assertTrue(richerPlan.pois().size() >= base.pois().size() + 3, base.pois().size() + " -> " + richerPlan.pois().size());
        assertTrue(TestPlans.lootSpent(richerPlan) > TestPlans.lootSpent(base));
        assertNotEquals(base, richerPlan);
    }

    @Test
    void dropBonusesAddWithinATypeAndStayApartAcrossTypes() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_QUANTITY_PERCENT, 10f),
                new AppliedEffect(ChartModifier.CHART_ITEM_PERCENT, 20f), new AppliedEffect(ChartModifier.CHART_REACTOR_ITEM_PERCENT, 40f),
                new AppliedEffect(ChartModifier.CHART_REACTOR_ITEM_PERCENT, 10f), new AppliedEffect(ChartModifier.CHART_CRAFTING_ITEM_PERCENT, 30f)));

        assertEquals(1.8f, context.dropMult(DropType.REACTOR), TOLERANCE);
        assertEquals(1.3f, context.dropMult(DropType.BRIDGE), TOLERANCE);
        assertEquals(1.3f, context.dropMult(DropType.HULL_ITEM), TOLERANCE);
        assertEquals(1.1f, context.dropMult(DropType.STAR_CHART), TOLERANCE);
        assertEquals(1.3f, context.dropMult(DropType.SUBROUTINE), TOLERANCE);
        assertEquals(1.4f, context.dropMult(DropType.CRAFTING_ITEM), TOLERANCE, "the hull item line only reaches hull items");
        assertEquals(1.1f, context.dropMult(DropType.WEAPON), TOLERANCE);
        assertEquals(1.1f, context.dropMult(DropType.COLONY_ITEM), TOLERANCE, "colony items read the item quantity too");
        assertEquals(0.5f, context.itemChances().extraOverParent(DropType.REACTOR), TOLERANCE);
        assertEquals(0f, context.itemChances().extraOverParent(DropType.BRIDGE), TOLERANCE);
        assertTrue(context.describe().contains("reactor +50%"), context.describe());
    }

    @Test
    void chartQualityCountsAsQuantityForEveryDropType() {
        ChartGenContext polished = ChartGenContext.of(List.of(), 12);

        assertEquals(12f, polished.quantityPercent(), TOLERANCE);
        for (DropType type : DropType.values()) {
            assertEquals(1.12f, polished.dropMult(type), TOLERANCE, type.name());
        }
        assertEquals(ItemChances.BASE, ChartGenContext.none().itemChances());
    }

    @Test
    void theLootTotalsListOnlyTheBonusesThatAreNotZero() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_QUANTITY_PERCENT, 23f),
                new AppliedEffect(ChartModifier.CHART_CRAFTING_ITEM_PERCENT, 47f), new AppliedEffect(ChartModifier.CHART_FLEET_SIZE_PERCENT, 30f)));

        List<String> lines = ChartLootTotals.lines(context).stream().map(StyledText::plain).toList();

        assertEquals(List.of("Item quantity +23%", "Enemy fleet size +30%", "Crafting items +47%"), lines);
        ChartGenContext sites = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_STATION_BUDGET_PERCENT, 30f)));
        assertEquals(List.of("Stations +30%"), ChartLootTotals.lines(sites).stream().map(StyledText::plain).toList());
        assertEquals(List.of("Rarity of hull items, unique items and crafting items +25%"),
                ChartLootTotals.lines(with(ChartModifier.CHART_ITEM_RARITY_PERCENT, 25f)).stream().map(StyledText::plain).toList());
        assertTrue(ChartLootTotals.lines(with(ChartModifier.CHART_BOSS_SIZE_PERCENT, 30f)).isEmpty());
    }

    @Test
    void aNegativeEffectValueReadsAsItsSize() {
        assertTrue(ChartModifier.CHART_SENSOR_RANGE_PERCENT.description(-30f).plain().contains("30%"));
        assertFalse(ChartModifier.CHART_SENSOR_RANGE_PERCENT.description(-30f).plain().contains("-30"));
    }

    @Test
    void modifierEffectScalesTheChartsOwnLinesAndPrefixRewardsButNotAddedLines() throws Exception {
        TestCsv.load("id", ChartPrefixRewards.PATH, new JSONArray().put(new JSONObject().put("id", "TEST_GATED_BOSS_SIZE").put("item_quantity", "low=5/mid=15/high=25")), ChartPrefixRewards::load);
        ChartGenContext plain = ChartGenContext.from(StarChartFixtures.fullChart(StarChartFixtures.TEST_GATED, 5L, 12))
                .withEffects(List.of(new AppliedEffect(ChartModifier.CHART_BOSS_SIZE_PERCENT, 10f)));
        ChartGenContext scaled = plain.withEffects(List.of(new AppliedEffect(ChartModifier.CHART_MODIFIER_EFFECT_PERCENT, 30f),
                new AppliedEffect(ChartModifier.CHART_MODIFIER_EFFECT_PERCENT, 20f)));
        float prefixQuantity = (float) ChartPrefixRewards.rewards("TEST_GATED_BOSS_SIZE", 12).stream().filter(line -> line.effect() == ChartModifier.CHART_QUANTITY_PERCENT)
                .mapToDouble(AppliedEffect::value).sum();

        assertEquals(BASE.bossSize() + 700f * 1.5f + 10f, scaled.adjust(BASE).bossSize(), TOLERANCE);
        assertEquals(BASE.officerLevelBonus() + 3, scaled.adjust(BASE).officerLevelBonus());
        assertEquals(25f, prefixQuantity, TOLERANCE);
        assertEquals(plain.quantityPercent() + prefixQuantity * 0.5f, scaled.quantityPercent(), TOLERANCE);
        assertEquals(BASE.bossSize() + 10f, with(ChartModifier.CHART_BOSS_SIZE_PERCENT, 10f).withEffects(List.of(
                new AppliedEffect(ChartModifier.CHART_MODIFIER_EFFECT_PERCENT, 50f))).adjust(BASE).bossSize(), TOLERANCE);
    }

    @Test
    void modifierEffectMakesMisfiresMoreFrequentLikeEveryOtherDrawbackGrows() {
        assertEquals(15f, ChartModifier.CHART_SHIELD_DAMAGE_TAKEN_PERCENT.withModifierEffect(10f, 1.5f), TOLERANCE);
        assertEquals(20f, ChartModifier.CHART_WEAPON_MISFIRE_SECONDS.withModifierEffect(30f, 1.5f), TOLERANCE);
    }

    @Test
    void modifierEffectRoundsWholeNumberLinesDownUntilTheyReachTheNextWholeNumber() {
        assertEquals(1f, ChartModifier.CHART_EXTRA_FLEETS.withModifierEffect(1f, 1.99f), TOLERANCE);
        assertEquals(2f, ChartModifier.CHART_EXTRA_FLEETS.withModifierEffect(1f, 2f), TOLERANCE);
        assertEquals(4f, ChartModifier.CHART_EXTRA_POIS.withModifierEffect(3f, 1.5f), TOLERANCE);
        assertEquals(3f, ChartModifier.CHART_OFFICER_LEVEL_BONUS.withModifierEffect(2f, 1.5f), TOLERANCE);
        assertEquals(-1f, ChartModifier.CHART_EXTRA_FLEETS.withModifierEffect(-1f, 1.5f), TOLERANCE);
    }

    @Test
    void bossSizeModifiersAddUpAndOverflowPastTheCapIntoFleetStrength() {
        boolean sawOverflow = false;
        boolean sawUnderCap = false;
        for (int tier = 10; tier <= 15; tier++) {
            ChartTier base = ChartTiers.forTier(tier);
            ChartGenContext gatedChart = ChartGenContext.from(StarChartFixtures.fullChart(StarChartFixtures.TEST_GATED, 5L, tier));
            ChartGenContext gatedAndWarded = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_BOSS_SIZE_PERCENT, 700f),
                    new AppliedEffect(ChartModifier.CHART_BOSS_SIZE_PERCENT, 540f)));
            assertEquals(base.bossSize() + 700f, gatedChart.adjust(base).bossSize(), TOLERANCE, "tier " + tier);
            for (ChartGenContext context : List.of(ChartGenContext.none(), gatedChart, gatedAndWarded)) {
                ChartTier adjusted = context.adjust(base);
                float bossSize = adjusted.bossSize();
                PlannedFleet boss = ChartContentPlanner.plannedBoss(adjusted, 0, ChartBossType.FLEET);
                assertEquals(ChartTier.fleetPoints(Math.min(ChartContentPlanner.BOSS_SIZE_CAP, bossSize)), boss.strength().combatPoints(), TOLERANCE,
                        "tier " + tier);
                assertEquals(ChartContentPlanner.overflowStrength(bossSize, ChartContentPlanner.BOSS_SIZE_CAP), boss.strengthBonus(), "tier " + tier);
                assertEquals(ChartContentPlanner.bossQuality(ChartContentPlanner.fleetQuality(adjusted)) / ChartTier.PERCENT, boss.strength().quality(),
                        TOLERANCE, "tier " + tier);
                if (bossSize > ChartContentPlanner.BOSS_SIZE_CAP) {
                    sawOverflow = true;
                    assertTrue(boss.strengthBonus() > 0, "tier " + tier);
                } else {
                    sawUnderCap = true;
                    assertEquals(0, boss.strengthBonus(), "tier " + tier);
                }
            }
        }
        assertTrue(sawOverflow);
        assertTrue(sawUnderCap);
    }

    @Test
    void aPlannedBossFleetCarriesTheChartsBossSize() {
        ChartGenContext gatedChart = ChartGenContext.from(StarChartFixtures.fullChart(StarChartFixtures.TEST_GATED, 5L, 12));
        ChartTier base = ChartTiers.forTier(12);
        for (long seed = 0; seed < 20; seed++) {
            ChartContentPlan plan = plan(gatedChart, seed, 12);
            float bossSize = gatedChart.adjust(base).bossSize();
            assertEquals(ChartTier.fleetPoints(Math.min(ChartContentPlanner.BOSS_SIZE_CAP, bossSize)), TestPlans.fleetPoints(plan, FleetRole.BOSS), TOLERANCE,
                    "seed " + seed);
        }
        ChartContentPlan plainPlan = plan(ChartGenContext.none(), 3L, 12);
        assertEquals(ChartTier.fleetPoints(base.bossSize()), TestPlans.fleetPoints(plainPlan, FleetRole.BOSS), TOLERANCE);
    }

    @Test
    void rolledFleetsPastTheFleetLimitMergeIntoTheRestAsSizeAndStrength() {
        int limit = StarChartSettings.DEFAULT_FLEET_LIMIT;
        assertEquals(new ChartFleetSpread(limit, 50f, 0), ChartFleetSpread.of(limit, 50f, 0, limit));
        ChartFleetSpread doubled = ChartFleetSpread.of(limit * 2, 50f, 0, limit);
        assertEquals(limit, doubled.fleets());
        assertEquals(87.5f, doubled.fleetSize(), TOLERANCE, "75% of the cut fleets' size goes to the kept fleets");
        assertEquals(25, doubled.strengthBonus(), "25% of it goes to their strength");
        assertEquals(limit + 2, ChartFleetSpread.of(limit * 2, 50f, 2, limit).fleets(), "crowded fleets still spawn");
        assertEquals(ChartContentPlanner.MAX_FLEETS, ChartFleetSpread.of(limit, 50f, 30, limit).fleets());
        assertEquals(1, ChartFleetSpread.of(2, 50f, -5, limit).fleets());
        ChartFleetSpread squeezed = ChartFleetSpread.of(7, 413f, 0, 4);
        assertEquals(ChartContentPlanner.FLEET_SIZE_CAP, squeezed.cappedFleetSize(), TOLERANCE);

        ChartTier overRolled = new ChartTier(15, 50f, limit * 2, limit * 2, 0, 0, 50f, 100, 100, 0f, 0f, 0f, 0f, false, 0f);
        for (long seed = 0; seed < 20; seed++) {
            ChartContentPlan plain = ChartContentPlanner.plan(seed, overRolled, List.of(), List.of(), faction -> true, ChartGenContext.none(), StarChartSettings.DEFAULT_FLEET_LIMIT, null);
            assertEquals(limit, TestPlans.count(plain, FleetRole.GUARD) + TestPlans.count(plain, FleetRole.PATROL), "seed " + seed);
            assertEquals(limit * ChartTier.fleetPoints(87.5f), TestPlans.fleetPoints(plain, FleetRole.GUARD) + TestPlans.fleetPoints(plain, FleetRole.PATROL), 1f, "seed " + seed);
            assertTrue(plain.fleets().stream().allMatch(fleet -> fleet.strengthBonus() == 25), plain.fleets().toString());
            ChartContentPlan crowdedPlan = ChartContentPlanner.plan(seed, overRolled, List.of(), List.of(), faction -> true,
                    with(ChartModifier.CHART_EXTRA_FLEETS, 3f), StarChartSettings.DEFAULT_FLEET_LIMIT, null);
            assertEquals(limit + 3, TestPlans.count(crowdedPlan, FleetRole.GUARD) + TestPlans.count(crowdedPlan, FleetRole.PATROL), "seed " + seed);
            ChartContentPlan fewer = ChartContentPlanner.plan(seed, overRolled, List.of(), List.of(), faction -> true, ChartGenContext.none(), 4, null);
            assertEquals(4, TestPlans.count(fewer, FleetRole.GUARD) + TestPlans.count(fewer, FleetRole.PATROL), "seed " + seed);
            assertTrue(fewer.fleets().stream().allMatch(fleet -> fleet.strengthBonus() > 25), fewer.fleets().toString());
        }
        for (int tier = ChartTiers.LOWEST_TIER; tier <= ChartTiers.HIGHEST_DROP_TIER; tier++) {
            for (long seed = 0; seed < 20; seed++) {
                ChartContentPlan binary = plan(with(ChartModifier.CHART_BASE_FLEETS, 1f), seed, tier);
                assertTrue(TestPlans.count(binary, FleetRole.GUARD) + TestPlans.count(binary, FleetRole.PATROL) <= limit, "tier " + tier + " seed " + seed);
            }
        }
    }

    @Test
    void chartQualityAddsOnePercentItemQuantityPerPoint() {
        ChartGenContext polished = ChartGenContext.of(List.of(), 12);
        assertFalse(polished.isEmpty());
        assertEquals(1f, polished.siteBudgetMult(ChartPoi.Kind.CACHE), TOLERANCE);
        assertEquals(1.12f, polished.dropMult(DropType.FEEDSTOCK), TOLERANCE);
        assertEquals(poiBudget(BASE), poiBudget(polished.adjust(BASE)), TOLERANCE);
        assertEquals(BASE.fleetSize(), polished.adjust(BASE).fleetSize(), TOLERANCE);
        assertSame(ChartGenContext.none(), ChartGenContext.of(List.of(), 0));

        ItemData plainData = ItemData.rolled(StarChartFixtures.definition("star_chart"), 3L, ItemRoll.atTier(5));
        StarChart plainChart = (StarChart) plainData.preview();
        StarChart polishedChart = (StarChart) plainData.withTraits(new ItemTraits(5, 12, null, null)).preview();
        ChartGenContext plainContext = ChartGenContext.from(plainChart);
        ChartGenContext polishedContext = ChartGenContext.from(polishedChart);

        assertEquals(plainContext.dropMult(DropType.FEEDSTOCK) + 0.12f, polishedContext.dropMult(DropType.FEEDSTOCK), TOLERANCE);
        assertEquals(plainContext.siteBudgetMult(ChartPoi.Kind.STATION), polishedContext.siteBudgetMult(ChartPoi.Kind.STATION), TOLERANCE);
        assertTrue(polishedChart.headerLines().stream().anyMatch(line -> line.plain().contains("12% increased quantity of items found in the system")),
                polishedChart.headerLines().toString());
        assertTrue(plainChart.headerLines().stream().noneMatch(line -> line.plain().contains("Quality")));
    }

    @Test
    void aChartThatRolledTheRetiredBountyModifierStillLoadsAndItsLineDoesNothing() {
        ItemData rolled = StarChartFixtures.withEveryModifier(StarChartFixtures.TEST_GATED, 5L, 12);
        List<RolledModifier> explicits = new ArrayList<>(rolled.explicits());
        explicits.add(new RolledModifier("CHART_REWARD_PERCENT", ModifierSlot.SUFFIX, List.of(new RolledLine("CHART_REWARD_PERCENT", 30f))));
        ItemData withBounty = ItemData.parse(new ItemData(rolled.definitionId(), rolled.seed(), explicits, rolled.frozenName(), rolled.traits()).encode());

        StarChart plain = (StarChart) rolled.preview();
        StarChart bounty = (StarChart) withBounty.preview();

        assertEquals(explicits.size(), withBounty.explicits().size());
        assertEquals(ChartGenContext.from(plain).describe(), ChartGenContext.from(bounty).describe());
        assertEquals(plain.slottedEffectLines(false, null).stream().map(line -> line.text().plain()).toList(),
                bounty.slottedEffectLines(false, null).stream().map(line -> line.text().plain()).toList());
    }

    @Test
    void eachSiteBudgetEffectRaisesOnlyItsOwnCategory() {
        assertEquals(1.25f, with(ChartModifier.CHART_CACHE_BUDGET_PERCENT, 25f).siteBudgetMult(ChartPoi.Kind.CACHE), TOLERANCE);
        assertEquals(1.25f, with(ChartModifier.CHART_DOMAIN_BUDGET_PERCENT, 25f).siteBudgetMult(ChartPoi.Kind.DOMAIN), TOLERANCE);
        assertEquals(1.25f, with(ChartModifier.CHART_STATION_BUDGET_PERCENT, 25f).siteBudgetMult(ChartPoi.Kind.STATION), TOLERANCE);
        assertEquals(1.25f, with(ChartModifier.CHART_DERELICT_BUDGET_PERCENT, 25f).siteBudgetMult(ChartPoi.Kind.DERELICT), TOLERANCE);

        ChartTier moreStations = with(ChartModifier.CHART_STATION_BUDGET_PERCENT, 50f).adjust(BASE);
        assertEquals(BASE.stationBudget() * 1.5f, moreStations.stationBudget(), TOLERANCE);
        assertEquals(BASE.cacheBudget(), moreStations.cacheBudget(), TOLERANCE);
        assertEquals(BASE.domainBudget(), moreStations.domainBudget(), TOLERANCE);
        assertEquals(BASE.derelictBudget(), moreStations.derelictBudget(), TOLERANCE);
    }

    @Test
    void siteBudgetPercentsAddWithinACategoryAndThePoiBudgetReachesEveryCategory() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_POI_BUDGET_PERCENT, 20f),
                new AppliedEffect(ChartModifier.CHART_DOMAIN_BUDGET_PERCENT, 30f), new AppliedEffect(ChartModifier.CHART_DOMAIN_BUDGET_PERCENT, 10f)));

        assertEquals(1.6f, context.siteBudgetMult(ChartPoi.Kind.DOMAIN), TOLERANCE, "percents add before they multiply");
        assertEquals(1.2f, context.siteBudgetMult(ChartPoi.Kind.CACHE), TOLERANCE);
        assertEquals(1.2f, context.siteBudgetMult(ChartPoi.Kind.STATION), TOLERANCE);
        assertEquals(1.2f, context.siteBudgetMult(ChartPoi.Kind.DERELICT), TOLERANCE);
        assertEquals(0f, with(ChartModifier.CHART_CACHE_BUDGET_PERCENT, -150f).siteBudgetMult(ChartPoi.Kind.CACHE), TOLERANCE);
        assertTrue(context.describe().contains("site budgets cache x1.20 domain x1.60 station x1.20 derelict x1.20"), context.describe());
    }
    @Test
    void itemRarityAddsUpAtTheRootAndOnlyShiftsTheRarityOfItemChances() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ITEM_RARITY_PERCENT, 30f),
                new AppliedEffect(ChartModifier.CHART_ITEM_RARITY_PERCENT, 20f)));

        assertEquals(50f, context.rarityPercent(DropType.ITEM), TOLERANCE);
        assertEquals(50f, context.itemRarityPercent(), TOLERANCE);
        assertEquals(0f, context.rarityPercent(DropType.HULL_ITEM), TOLERANCE);
        for (DropType type : DropType.values()) {
            assertEquals(1.5f, context.itemChances().rarity(type), TOLERANCE, type.name());
            assertEquals(1f, context.itemChances().quantity(type), TOLERANCE, type.name());
            assertEquals(1f, ChartGenContext.none().itemChances().rarity(type), TOLERANCE, type.name());
        }
        assertEquals(1.5f, context.itemChances().scaled(2f).rarity(DropType.BRIDGE), TOLERANCE);
    }

    @Test
    void aNodesRarityPercentReachesOnlyTheDropTypesBelowIt() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_INHIBITOR_PERCENT, 0f)));
        context.addRarityPercent(DropType.INHIBITOR, 40f);

        assertEquals(1.4f, context.itemChances().rarity(DropType.INHIBITOR), TOLERANCE);
        assertEquals(1f, context.itemChances().rarity(DropType.ENGRAM), TOLERANCE);
        assertEquals(1f, context.itemChances().rarity(DropType.CRAFTING_ITEM), TOLERANCE);
        assertEquals(0f, context.itemRarityPercent(), TOLERANCE);
    }

    @Test
    void theSchematicAndCraftingSubcategoryLinesAddAtTheirOwnNodes() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_SCHEMATIC_PERCENT, 10f),
                new AppliedEffect(ChartModifier.CHART_BASIC_CRAFTING_ITEM_PERCENT, 20f), new AppliedEffect(ChartModifier.CHART_ENGRAM_PERCENT, 30f),
                new AppliedEffect(ChartModifier.CHART_INHIBITOR_PERCENT, 40f), new AppliedEffect(ChartModifier.CHART_CRAFTING_ITEM_PERCENT, 50f)));

        assertEquals(1.1f, context.itemChances().quantity(DropType.SCHEMATIC), TOLERANCE);
        assertEquals(1f, context.itemChances().quantity(DropType.HULL_ITEM), TOLERANCE);
        assertEquals(1.5f, context.itemChances().quantity(DropType.CRAFTING_ITEM), TOLERANCE);
        assertEquals(1.7f, context.itemChances().quantity(DropType.BASIC_CRAFTING_ITEM), TOLERANCE);
        assertEquals(1.8f, context.itemChances().quantity(DropType.ENGRAM), TOLERANCE);
        assertEquals(1.9f, context.itemChances().quantity(DropType.INHIBITOR), TOLERANCE);
        for (DropType node : List.of(DropType.SCHEMATIC, DropType.BASIC_CRAFTING_ITEM, DropType.ENGRAM, DropType.INHIBITOR)) {
            assertNotNull(ChartModifier.forDropType(node), node.name());
        }
    }

    @Test
    void systemRuleLinesSetTheirFlagsAndEnemyNodeGrantsCollapse() {
        ChartGenContext context = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_TWINNED_BOSS, 1f),
                new AppliedEffect(ChartModifier.CHART_NO_COMBAT_CRUISERS, 1f), new AppliedEffect(ChartModifier.CHART_NO_COMBAT_FRIGATES, 1f),
                new AppliedEffect(ChartModifier.CHART_SHIELD_DAMAGE_TAKEN_PERCENT, 20f), new AppliedEffect(ChartModifier.CHART_UNSHIELDED_SHIELD_DAMAGE_TAKEN_PERCENT, 100f),
                new AppliedEffect(ChartModifier.CHART_ARMOR_PERCENT, -90f), new AppliedEffect(ChartModifier.CHART_NO_SHIP_SYSTEMS, 1f),
                new AppliedEffect(ChartModifier.CHART_COMMAND_POINT_RATE_PERCENT, -40f),
                new AppliedEffect(ChartModifier.CHART_SEVERED_COMMAND_POINT_RATE_PERCENT, -90f), new AppliedEffect(ChartModifier.CHART_FORCED_AUTOPILOT, 1f),
                new AppliedEffect(ChartModifier.CHART_ARC_STRIKE_EMP_FLAT, 800f), new AppliedEffect(ChartModifier.CHART_WEAPON_MISFIRE_SECONDS, 30f),
                new AppliedEffect(ChartModifier.CHART_WEAPON_AND_ENGINE_REPAIR_SPEED_PERCENT, -40f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_REFRACTING_PROJECTILES, 1f),
                new AppliedEffect(ChartModifier.CHART_ENEMY_REFRACTING_PROJECTILES, 1f)));

        assertTrue(context.twinnedBoss());
        assertEquals(Set.of(HullSize.CRUISER, HullSize.FRIGATE), context.bannedCombatHullSizes());
        assertTrue(context.battleRules().shipSystemsDisabled());
        assertTrue(context.battleRules().autopilotForced());
        assertEquals(800f, context.battleRules().arcStrikeEmp(), TOLERANCE);
        assertEquals(1f / 30f, context.battleRules().weaponMisfireRate(), TOLERANCE);
        assertEquals(0.6f, context.fleetStatMults().get(ChartFleetStat.WEAPON_AND_ENGINE_REPAIR_SPEED), TOLERANCE);
        assertEquals(2.2f, context.fleetStatMults().get(ChartFleetStat.SHIELD_DAMAGE_TAKEN), TOLERANCE);
        assertEquals(0.1f, context.fleetStatMults().get(ChartFleetStat.ARMOR), TOLERANCE);
        assertEquals(0.1f, context.fleetStatMults().get(ChartFleetStat.COMMAND_POINT_RATE), TOLERANCE);
        assertEquals(Set.of("refracting_projectiles_1"), context.enemyGrantedNodeIds());
        assertFalse(ChartGenContext.none().twinnedBoss());
        assertTrue(ChartGenContext.none().bannedCombatHullSizes().isEmpty());
        assertEquals(ChartBattleRules.NONE, ChartGenContext.none().battleRules());
    }
}
