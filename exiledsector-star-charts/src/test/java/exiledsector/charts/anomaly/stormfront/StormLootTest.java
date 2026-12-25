package exiledsector.charts.anomaly.stormfront;

import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.stellarflares.StellarFlares;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.charts.run.ChartRun;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.LuckyRolls;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StormLootTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final String RIFT = "abyssal_rift";
    private static final String BELT = "storm_belt";
    private static final String CHRONAL = "TIMEFLOW_PERCENT_ABYSSAL_RIFT";
    private static final String CHARGED = "ARMOR_PERCENT_STORM_BELT";
    private static final String PLASMATIC = "SHIELD_UPKEEP_MULT_ABYSSAL_RIFT";
    private static final String BRIDGE = "test_bridge";
    private static final String EMITTER = "test_emitter";
    private static final String RELIC = "test_relic";
    private static final Predicate<String> EVERY_BIOME_OPEN = biomeId -> true;

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(modifierRow(CHRONAL, "TIMEFLOW_PERCENT:3:5", "Chronal"))
                .put(modifierRow(CHARGED, "ARMOR_PERCENT:3:5", "Charged"))
                .put(modifierRow(PLASMATIC, "SHIELD_UPKEEP_MULT:-20:-15", "Plasmatic")));
        ItemDefinitions.register(List.of(
                definition(BRIDGE, HullItemType.BRIDGE, false),
                definition(EMITTER, HullItemType.SHIELD_GENERATOR, false),
                definition(RELIC, HullItemType.BRIDGE, true)));
        BiomeModifiers.register(new JSONArray()
                .put(biomeRow(CHRONAL, RIFT, "bridge"))
                .put(biomeRow(CHARGED, BELT, "bridge"))
                .put(biomeRow(PLASMATIC, RIFT, "shield_generator")));
    }

    private static JSONObject modifierRow(String id, String lines, String name) throws Exception {
        return new JSONObject().put("id", id).put("affix", "prefix").put("scopes", "hull_item").put("lines", lines).put("name", name);
    }

    private static JSONObject biomeRow(String modifierId, String biomeId, String item) throws Exception {
        return new JSONObject().put("modifier", modifierId).put("biome", biomeId).put("item", item);
    }

    private static ItemDefinition definition(String id, HullItemType kind, boolean unique) {
        TestItemDefinition definition = TestItemDefinition.definition(id, kind);
        return (unique ? definition.unique().uniqueModifiers(PoolEntry.of(ModifierSlot.UNIQUE, "HULL_PERCENT", 4f, 6f, 1f))
                : definition.prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 4f, 6f, 1f))).build();
    }

    private static ItemData dropped(String definitionId, long seed) {
        return ItemData.rolled(ItemDefinitions.get(definitionId), seed);
    }

    private static List<String> biomeModifiersOn(ItemData item) {
        return item.explicits().stream().map(RolledModifier::modifierId).filter(BiomeModifiers::isBiomeModifier).toList();
    }

    private static float biomeMagnitude(ItemData item) {
        return item.explicits().stream().filter(rolled -> BiomeModifiers.isBiomeModifier(rolled.modifierId())).findFirst().orElseThrow()
                .lines().get(0).magnitude();
    }

    private static RolledModifier ownModifier(ItemData item) {
        return item.explicits().stream().filter(rolled -> !BiomeModifiers.isBiomeModifier(rolled.modifierId())).findFirst().orElseThrow();
    }

    @Test
    void aSolarFrontMakesTheBiomeModifierLuckyAndLeavesTheRestAlone() {
        int changed = 0;
        for (long seed = 0L; seed < 100L; seed++) {
            ItemData item = StormLoot.withBiomeModifier(dropped(BRIDGE, seed), RIFT, EVERY_BIOME_OPEN);

            ItemData solar = StormLoot.shapedByFront(item, null, true, 0f);

            assertTrue(biomeMagnitude(solar) >= biomeMagnitude(item));
            assertEquals(ownModifier(item), ownModifier(solar));
            changed += item.equals(solar) ? 0 : 1;
        }
        assertTrue(changed > 10, "changed " + changed);
    }

    @Test
    void goldenHourRollsASolarFrontsBiomeModifierAsOftenAsTheFlares() {
        game.sector();
        ChartRun run = LiveAnomalyRuns.run(LiveAnomalyRuns.SITE_TIER, StellarFlares.ANOMALY_ID, StormFront.ANOMALY_ID);
        run.recordAtlasTreeLines(List.of(new AppliedEffect(ChartModifier.CHART_STORM_FRONT_LUCKY_BIOME_MODIFIERS, 1f),
                new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_LUCKY_ROLLS, 4f)));
        Predicate<RolledModifier> biomeModifier = rolled -> BiomeModifiers.isBiomeModifier(rolled.modifierId());
        int luckier = 0;
        for (long seed = 0L; seed < 100L; seed++) {
            ItemData item = StormLoot.withBiomeModifier(dropped(BRIDGE, seed), RIFT, EVERY_BIOME_OPEN);

            ItemData solar = StormLoot.shapedByFront(item, run, true, 0f);

            assertEquals(LuckyRolls.withLuckyModifiers(item, biomeModifier, 4), solar);
            assertEquals(ownModifier(item), ownModifier(solar));
            luckier += solar.equals(StormLoot.shapedByFront(item, null, true, 0f)) ? 0 : 1;
        }
        assertTrue(luckier > 0, "luckier " + luckier);
    }

    @Test
    void dropsFromACapturedFrontCanCarryAnImmutableModifier() {
        for (long seed = 0L; seed < 20L; seed++) {
            ItemData item = StormLoot.withBiomeModifier(dropped(BRIDGE, seed), RIFT, EVERY_BIOME_OPEN);

            assertEquals(1L, StormLoot.shapedByFront(item, null, false, 100f).explicits().stream().filter(RolledModifier::immutable).count());
            assertSame(item, StormLoot.shapedByFront(item, null, false, 0f));
        }
    }

    @Test
    void aStormDropTakesItsSystemBiomesModifierForItsPart() {
        for (long seed = 0L; seed < 20L; seed++) {
            assertEquals(List.of(CHRONAL), biomeModifiersOn(StormLoot.withBiomeModifier(dropped(BRIDGE, seed), RIFT, EVERY_BIOME_OPEN)));
        }
    }

    @Test
    void aSystemWithoutABiomeModifierGivesARandomOpenBiomesOne() {
        Set<String> granted = new HashSet<>();
        Random seeds = new Random(5L);
        for (int drop = 0; drop < 40; drop++) {
            List<String> modifiers = biomeModifiersOn(StormLoot.withBiomeModifier(dropped(BRIDGE, seeds.nextLong()), "normal", EVERY_BIOME_OPEN));

            assertEquals(1, modifiers.size());
            granted.addAll(modifiers);
        }
        assertEquals(Set.of(CHRONAL, CHARGED), granted);
    }

    @Test
    void aBiomeThePlayerCannotReachYetIsLeftOutOfTheRandomPick() {
        for (long seed = 0L; seed < 20L; seed++) {
            assertEquals(List.of(CHARGED), biomeModifiersOn(StormLoot.withBiomeModifier(dropped(BRIDGE, seed), "normal", BELT::equals)));
        }
    }

    @Test
    void anItemAlreadyCarryingABiomeModifierGetsNothingMore() {
        ItemData touched = StormLoot.withBiomeModifier(dropped(BRIDGE, 3L), BELT, EVERY_BIOME_OPEN);

        assertSame(touched, StormLoot.withBiomeModifier(touched, RIFT, EVERY_BIOME_OPEN));
    }

    @Test
    void uniquesAndItemsWithNothingOpenToTakeAreLeftAlone() {
        ItemData relic = dropped(RELIC, 3L);
        ItemData emitter = dropped(EMITTER, 3L);

        assertSame(relic, StormLoot.withBiomeModifier(relic, RIFT, EVERY_BIOME_OPEN));
        assertSame(emitter, StormLoot.withBiomeModifier(emitter, BELT, biomeId -> false));
        assertEquals(List.of(PLASMATIC), biomeModifiersOn(StormLoot.withBiomeModifier(emitter, BELT, EVERY_BIOME_OPEN)));
    }
}
