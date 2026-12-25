package exiledsector.charts.loot;

import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierSources;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.ui.inspect.CodexModifierTable;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeModifiersTest {

    private static final String RIFT = "abyssal_rift";
    private static final String CHRONAL = "TIMEFLOW_PERCENT_ABYSSAL_RIFT";
    private static final String PLASMATIC = "SHIELD_UPKEEP_MULT_ABYSSAL_RIFT";
    private static final String BRIDGE = "test_bridge";
    private static final String RELIC = "test_relic";
    private static final String EMITTER = "test_emitter";

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(modifierRow(CHRONAL, "prefix", "TIMEFLOW_PERCENT:3:5", "Chronal"))
                .put(modifierRow(PLASMATIC, "prefix", "SHIELD_UPKEEP_MULT:-20:-15", "Plasmatic")));
        ItemDefinitions.register(List.of(
                definition(BRIDGE, HullItemType.BRIDGE).build(),
                TestItemDefinition.definition(RELIC, HullItemType.BRIDGE).unique().uniqueModifiers(PoolEntry.of(ModifierSlot.UNIQUE, "HULL_PERCENT", 4f, 6f, 1f))
                        .build(),
                definition(EMITTER, HullItemType.SHIELD_GENERATOR).build()));
    }

    private static JSONObject modifierRow(String id, String slot, String lines, String name) throws Exception {
        return new JSONObject().put("id", id).put("affix", slot).put("scopes", "hull_item").put("lines", lines).put("name", name);
    }

    private static JSONObject biomeRow(String modifierId, String biomeId, String item) throws Exception {
        return new JSONObject().put("modifier", modifierId).put("biome", biomeId).put("item", item);
    }

    private static TestItemDefinition definition(String id, HullItemType kind) {
        return TestItemDefinition.definition(id, kind).prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 4f, 6f, 1f));
    }

    private static boolean carries(ItemData item, String modifierId) {
        return item.explicits().stream().map(RolledModifier::modifierId).anyMatch(modifierId::equals);
    }

    @Test
    void theCodexTableListsEachBiomesModifierForItsPartOnly() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(PLASMATIC, "storm_belt", "bridge")).put(biomeRow(CHRONAL, RIFT, "bridge")));

        assertEquals(List.of(CHRONAL, PLASMATIC), BiomeModifiers.CODEX_TABLE.rows(HullItemType.BRIDGE).stream().map(CodexModifierTable.Row::modifierId).toList());
        assertEquals(List.of(), BiomeModifiers.CODEX_TABLE.rows(HullItemType.REACTOR));
    }

    @Test
    void eachRowReservesItsModifierForItsBiomeAndPart() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge")).put(biomeRow(PLASMATIC, RIFT, "shield_generator")));

        assertEquals(BiomeModifiers.OWNER_PREFIX + RIFT, ModifierSources.owner(CHRONAL));
        assertEquals(BiomeModifiers.headerKey(RIFT), ModifierSources.headerKey(PLASMATIC));
        assertEquals(Set.of(HullItemType.BRIDGE), ModifierSources.all().get(CHRONAL).parts());
        assertEquals(Set.of(HullItemType.SHIELD_GENERATOR), ModifierSources.all().get(PLASMATIC).parts());
        assertEquals(List.of(CHRONAL), BiomeModifiers.modifiersFor(RIFT, HullItemType.BRIDGE));
        assertEquals(List.of(PLASMATIC), BiomeModifiers.modifiersFor(RIFT, HullItemType.SHIELD_GENERATOR));
        assertEquals(List.of(), BiomeModifiers.modifiersFor(RIFT, HullItemType.REACTOR));
        assertEquals(List.of(), BiomeModifiers.modifiersFor("normal", HullItemType.BRIDGE));
    }

    @Test
    void oneModifierOnTwoPartsOfABiomeReservesBothParts() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge")).put(biomeRow(CHRONAL, RIFT, "shield_generator")));

        assertEquals(Set.of(HullItemType.BRIDGE, HullItemType.SHIELD_GENERATOR), ModifierSources.all().get(CHRONAL).parts());
        assertEquals(List.of(CHRONAL), BiomeModifiers.modifiersFor(RIFT, HullItemType.SHIELD_GENERATOR));
    }

    @Test
    void aBiomeCanGiveOnePartSeveralModifiersWhileANonHullModifierOrAnUnweightedRowIsSkipped() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge")).put(biomeRow(PLASMATIC, RIFT, "bridge").put("weight", "250"))
                .put(biomeRow("MISSING_MODIFIER", RIFT, "reactor")));

        assertEquals(List.of(CHRONAL, PLASMATIC), BiomeModifiers.modifiersFor(RIFT, HullItemType.BRIDGE));
        assertEquals(BiomeModifiers.DEFAULT_WEIGHT, BiomeModifiers.weightOf(CHRONAL), 1e-6f);
        assertEquals(250f, BiomeModifiers.weightOf(PLASMATIC), 1e-6f);
        assertEquals(List.of(), BiomeModifiers.modifiersFor(RIFT, HullItemType.REACTOR));

        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge").put("weight", "0")));
        assertFalse(ModifierSources.isReserved(CHRONAL));
    }

    @Test
    void aBiomeDropPicksAmongItsPartsModifiersByWeight() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge").put("weight", "750"))
                .put(biomeRow(PLASMATIC, RIFT, "bridge").put("weight", "250")));
        int grants = 4000;
        int plasmatic = 0;
        Random random = new Random(7L);
        for (int grant = 0; grant < grants; grant++) {
            ItemData granted = BiomeModifiers.grant(ItemData.rolled(ItemDefinitions.get(BRIDGE), random.nextLong()), RIFT, random);
            if (carries(granted, PLASMATIC)) {
                plasmatic++;
            }
        }

        assertEquals(0.25f, plasmatic / (float) grants, 0.03f);
    }

    @Test
    void aboutThirtyPercentOfTheBiomesDropsGainTheModifier() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge")));
        int drops = 2000;
        int touched = 0;
        Random seeds = new Random(1L);
        for (int drop = 0; drop < drops; drop++) {
            if (carries(BiomeModifiers.onDrop(ItemData.rolled(ItemDefinitions.get(BRIDGE), seeds.nextLong()), RIFT), CHRONAL)) {
                touched++;
            }
        }

        assertEquals(BiomeModifiers.DROP_CHANCE, touched / (float) drops, 0.04f);
    }

    @Test
    void aDropInTheBiomeGainsItsPartsModifierAndOnlyThere() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge")));
        long seed = 0L;
        while (!carries(BiomeModifiers.onDrop(ItemData.rolled(ItemDefinitions.get(BRIDGE), seed), RIFT), CHRONAL)) {
            seed++;
        }
        ItemData bridge = ItemData.rolled(ItemDefinitions.get(BRIDGE), seed);
        ItemData emitter = ItemData.rolled(ItemDefinitions.get(EMITTER), seed);
        ItemData relic = ItemData.rolled(ItemDefinitions.get(RELIC), seed);

        ItemData riftBridge = BiomeModifiers.onDrop(bridge, RIFT);

        assertTrue(carries(riftBridge, CHRONAL));
        assertEquals(riftBridge, BiomeModifiers.onDrop(bridge, RIFT));
        assertSame(bridge, BiomeModifiers.onDrop(bridge, "normal"));
        assertSame(emitter, BiomeModifiers.onDrop(emitter, RIFT));
        assertSame(relic, BiomeModifiers.onDrop(relic, RIFT));
    }

    @Test
    void anItemCarryingABiomeModifierNamesItsBiome() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge")));
        long seed = 0L;
        while (!carries(BiomeModifiers.onDrop(ItemData.rolled(ItemDefinitions.get(BRIDGE), seed), RIFT), CHRONAL)) {
            seed++;
        }
        ItemData plain = ItemData.rolled(ItemDefinitions.get(BRIDGE), seed);

        assertEquals(RIFT, BiomeModifiers.biomeOf(Item.create("rift", BRIDGE, seed, BiomeModifiers.onDrop(plain, RIFT).explicits())));
        assertNull(BiomeModifiers.biomeOf(Item.create("plain", BRIDGE, seed, plain.explicits())));
    }

    @Test
    void unregisteringReleasesTheReservations() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(CHRONAL, RIFT, "bridge")));

        BiomeModifiers.unregisterAll();

        assertFalse(ModifierSources.isReserved(CHRONAL));
        assertEquals(List.of(), BiomeModifiers.modifiersFor(RIFT, HullItemType.BRIDGE));
    }

    @Test
    void aPartListsTheModifiersEveryBiomeGivesIt() throws Exception {
        BiomeModifiers.register(new JSONArray().put(biomeRow(PLASMATIC, "test_nebula", "bridge")).put(biomeRow(CHRONAL, RIFT, "bridge"))
                .put(biomeRow(CHRONAL, RIFT, "shield_generator")));

        assertEquals(List.of(PLASMATIC, CHRONAL), BiomeModifiers.modifiersFor(HullItemType.BRIDGE));
        assertEquals(List.of(CHRONAL), BiomeModifiers.modifiersFor(HullItemType.SHIELD_GENERATOR));
        assertEquals(List.of(), BiomeModifiers.modifiersFor(HullItemType.REACTOR));
    }
}
