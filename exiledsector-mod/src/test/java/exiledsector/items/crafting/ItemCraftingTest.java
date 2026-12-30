package exiledsector.items.crafting;

import com.fs.starfarer.api.campaign.CargoAPI;
import exiledsector.i18n.Style;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemKind;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.material.TestCraftingMaterials;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.ItemNames;
import exiledsector.items.TestItems;
import org.mockito.Mockito;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import exiledsector.skills.tags.TagWeights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemCraftingTest {

    private static final String FEEDSTOCK = ItemDisassembly.FEEDSTOCK_ITEM_ID;
    private final ItemStore store = new ItemStore();
    private final CargoAPI cargo = mock(CargoAPI.class);

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row(HullItemRows.MILITARY, "bridge", HullItemRows.MILITARY_PREFIXES,
                        HullItemRows.MILITARY_SUFFIXES))
                .put(HullItemRows.uniqueRow("relic_a", "reactor", "HULL_MULT:4:6; ARMOR_PERCENT:6:9"))
                .put(HullItemRows.uniqueRow("relic_b", "crew_quarters", "FLUX_CAPACITY_MULT:4:6")));
        ItemNames.registerWords(new JSONObject().put(HullItemRows.MILITARY, new JSONObject().put("style", "codename")
                .put("first", new JSONArray(List.of("Thule"))).put("second", new JSONArray(List.of("Doctrine")))));
    }

    private Item common() {
        List<RolledLine> effects = List.of(new RolledLine("FLUX_CAPACITY_MULT", 5f), new RolledLine("ARMOR_PERCENT", 7f));
        return store.add(HullItemRows.data(HullItemRows.MILITARY, 1L, effects, null));
    }

    private void owns(String commodityId, float quantity) {
        when(cargo.getQuantity(CargoAPI.CargoItemType.SPECIAL, MaterialItems.data(commodityId))).thenReturn(quantity);
    }

    @Test
    void augmentingFillsUpToTwoPrefixesAndTwoSuffixesWithoutRepeats() {
        Item item = common();
        Random random = new Random(3L);

        assertNotNull(ItemCrafting.augment(item, random, TagWeights.NONE));
        assertNotNull(ItemCrafting.augment(item, random, TagWeights.NONE));

        ItemDefinition definition = item.definition();
        Set<String> names = new HashSet<>();
        RolledModifier.lines(item.explicits()).forEach(effect -> names.add(effect.effectName()));
        assertEquals(4, names.size());
        assertEquals(2, names.stream().filter(name -> TestItems.isPrefix(definition, name)).count());
        assertEquals(2, names.stream().filter(name -> TestItems.isSuffix(definition, name)).count());
        assertTrue(TestItems.isPrefix(definition, RolledModifier.lines(item.explicits()).get(1).effectName()), "prefixes stay ahead of suffixes");
        assertTrue(TestItems.isSuffix(definition, RolledModifier.lines(item.explicits()).get(2).effectName()), "suffixes follow the prefixes");
        for (RolledLine effect : RolledModifier.lines(item.explicits())) {
            PoolEntry range = TestItems.poolEntry(definition, effect.effectName());
            assertTrue(effect.magnitude() >= range.line().min() && effect.magnitude() <= range.line().max(), effect.effectName());
        }
        assertFalse(ItemCrafting.canUse(Nanoswarm.AUGMENTATION, item, definitionAllowed -> true));
        assertNull(ItemCrafting.augment(item, random, TagWeights.NONE));
    }

    @Test
    void uniquesNeverGainLoseSwapOrLockModifiersButCanBeTunedCorruptedAndMetamorphosedUntilCorrupted() {
        Item unique = store.add(ItemDefinitions.get("relic_a"), 5L);

        for (Nanoswarm modifierChange : List.of(Nanoswarm.AUGMENTATION, Nanoswarm.RESHAPING, Nanoswarm.ANNULMENT, Nanoswarm.IMMUTABLE)) {
            assertFalse(ItemCrafting.canUse(modifierChange, unique, definition -> true), modifierChange.name());
        }
        assertTrue(ItemCrafting.canUse(Nanoswarm.TUNING, unique, definition -> true));
        assertTrue(ItemCrafting.canUse(Nanoswarm.CORRUPTION, unique, definition -> true));
        assertTrue(ItemCrafting.canUse(Nanoswarm.METAMORPH, unique, definition -> true));
        assertFalse(ItemCrafting.canUse(Nanoswarm.METAMORPH, common(), definition -> true));

        unique.corrupt(CorruptionOutcome.NOTHING);
        assertFalse(ItemCrafting.canUse(Nanoswarm.METAMORPH, unique, definition -> true));
        assertEquals("ui.craftingBench.notice.corruptedItem", ItemCrafting.verdict(Nanoswarm.METAMORPH, unique, definition -> true, List.of()).refusalKey());
    }

    @Test
    void metamorphSwapsAUniqueForADifferentOneInTheSameStorageSlot() {
        Item first = common();
        Item unique = store.add(ItemDefinitions.get("relic_a"), 5L);

        Item replacement = ItemCrafting.metamorph(store, unique, new Random(2L), definition -> true);

        assertNotNull(replacement);
        assertEquals("relic_b", replacement.definitionId());
        assertEquals(ItemKind.CREW_QUARTERS, replacement.kind());
        assertEquals(unique.id(), replacement.id());
        assertEquals(List.of(first, replacement), store.owned());
        assertSame(replacement, store.find(unique.id()));
    }

    @Test
    void synthesisingACraftingItemTradesItsPartsCostForOneCraftingItem() {
        owns(FEEDSTOCK, 10f);

        assertTrue(ItemCrafting.grow(Nanoswarm.AUGMENTATION, TestCraftingMaterials.cargoOnly(cargo)));

        verify(cargo).removeItems(CargoAPI.CargoItemType.SPECIAL, MaterialItems.data(FEEDSTOCK), Nanoswarm.AUGMENTATION.feedstockCost());
        verify(cargo).addSpecial(MaterialItems.data(Nanoswarm.AUGMENTATION.itemId()), 1);
    }

    @Test
    void usingACraftingItemSpendsOneOnlyWhenItWorks() {
        Item item = common();
        String recalibration = Nanoswarm.TUNING.itemId();
        owns(recalibration, 0f);
        assertNull(ItemCrafting.use(Nanoswarm.TUNING, item, TestCraftingMaterials.cargoOnly(cargo), store, new Random(1L), definition -> true, Set.of()));
        verify(cargo, never()).removeItems(Mockito.any(), Mockito.any(), anyFloat());

        owns(recalibration, 2f);
        assertSame(item, ItemCrafting.use(Nanoswarm.TUNING, item, TestCraftingMaterials.cargoOnly(cargo), store, new Random(1L),
                definition -> true, Set.of()));
        verify(cargo).removeItems(CargoAPI.CargoItemType.SPECIAL, MaterialItems.data(recalibration), 1);

        owns(Nanoswarm.METAMORPH.itemId(), 1f);
        assertNull(ItemCrafting.use(Nanoswarm.METAMORPH, item, TestCraftingMaterials.cargoOnly(cargo), store, new Random(1L), definition -> true, Set.of()));
        assertNotEquals(0, RolledModifier.lines(item.explicits()).size());
    }

    @Test
    void immutableFreezesOneModifierOnceAndTuningLeavesItAlone() {
        Item item = common();

        assertTrue(ItemCrafting.canUse(Nanoswarm.IMMUTABLE, item, definition -> true));
        assertSame(item, ItemCrafting.makeImmutable(item, new Random(4L), Set.of()));
        RolledModifier locked = item.explicits().stream().filter(RolledModifier::immutable).findFirst().orElseThrow();
        assertEquals(1, item.explicits().stream().filter(RolledModifier::immutable).count());
        assertFalse(ItemCrafting.canUse(Nanoswarm.IMMUTABLE, item, definition -> true));
        assertNull(ItemCrafting.makeImmutable(item, new Random(5L), Set.of()));
        for (long seed = 0; seed < 20; seed++) {
            ItemCrafting.tune(item, new Random(seed), Set.of());
            assertTrue(item.explicits().contains(locked), "the fixed effect keeps its rolled value");
        }
        assertTrue(item.effectLines(false).stream().anyMatch(line -> line.spans().stream().anyMatch(span -> span.style() == Style.IMMUTABLE)));
        assertTrue(item.effectLines(false).stream().noneMatch(line -> line.plain().contains("(Immutable)")));
    }

    @Test
    void annullingRemovesOneUnfixedEffectUntilOnlyTheFixedOneIsLeft() {
        Item item = common();
        ItemCrafting.makeImmutable(item, new Random(4L), Set.of());
        RolledModifier locked = item.explicits().stream().filter(RolledModifier::immutable).findFirst().orElseThrow();

        assertTrue(ItemCrafting.canUse(Nanoswarm.ANNULMENT, item, definition -> true));
        assertSame(item, ItemCrafting.annul(item, new Random(1L), Set.of()));
        assertEquals(List.of(locked), item.explicits(), "fixed effects are never removed");
        assertFalse(ItemCrafting.canUse(Nanoswarm.ANNULMENT, item, definition -> true));
        assertNull(ItemCrafting.annul(item, new Random(1L), Set.of()));
    }

    @Test
    void replicatingAddsAMirroredCopyThatNoCraftingItemCanModify() {
        Item original = common();
        owns(Nanoswarm.REPLICATION.itemId(), 1f);

        Item copy = ItemCrafting.use(Nanoswarm.REPLICATION, original, TestCraftingMaterials.cargoOnly(cargo), store, new Random(1L),
                definition -> true, Set.of());

        assertNotNull(copy);
        assertNotEquals(original.id(), copy.id());
        assertEquals(List.of(original, copy), store.owned());
        assertTrue(copy.mirrored());
        assertFalse(original.mirrored());
        assertEquals(original.explicits(), copy.explicits());
        assertEquals(original.implicits(), copy.implicits());
        assertEquals(original.name(), copy.name());
        for (Nanoswarm craftingItem : Nanoswarm.values()) {
            assertFalse(ItemCrafting.canUse(craftingItem, copy, definition -> true), craftingItem + " must not modify a mirrored item");
        }
        assertTrue(ItemCrafting.canUse(Nanoswarm.REPLICATION, original, definition -> true));
        assertTrue(copy.headerLines().stream().anyMatch(line -> line.plain().equals("Mirrored")));
        verify(cargo).removeItems(CargoAPI.CargoItemType.SPECIAL, MaterialItems.data(Nanoswarm.REPLICATION.itemId()), 1);
    }
}
