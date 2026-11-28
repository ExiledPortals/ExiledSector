package exiledsector.items.crafting.material;

import exiledsector.ProjectFiles;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemKind;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.CraftingContext;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ModifierSources;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.ui.inspect.CodexModifierTable;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EngramTest {

    private static final String REVENANT = "exiledSector_test_revenant";
    private static final String VIGIL = "exiledSector_test_vigil";
    private static final String GRANTED_PREFIX = "HULL_PERCENT_ANOMALOUS_DEBRIS";
    private static final String GRANTED_SUFFIX = "BEAM_WEAPON_RANGE_PERCENT_ANOMALOUS_DEBRIS";
    private static final String BASE = "test_bridge";
    private static final String RELIC = "test_relic";
    private final ItemStore store = new ItemStore();

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow(GRANTED_PREFIX, "prefix", "HULL_PERCENT:15:15", "Revenant"))
                .put(HullItemRows.modifierRow(GRANTED_SUFFIX, "suffix", "BEAM_WEAPON_RANGE_PERCENT:20:30", "Vigil")));
        ItemDefinitions.register(List.of(
                definition(BASE, false, List.of(prefix("HULL_PERCENT"), prefix("FLUX_CAPACITY_MULT"), prefix("FLUX_DISSIPATION_MULT")),
                        List.of(suffix("BEAM_WEAPON_RANGE_PERCENT"), suffix("ARMOR_PERCENT"), suffix("HULL_MULT"))),
                definition(RELIC, true, List.of(prefix("ARMOR_PERCENT")), List.of())));
        Engrams.register(new JSONArray()
                .put(craftingItemRow(REVENANT, GRANTED_PREFIX, "hull_item", 1))
                .put(craftingItemRow(VIGIL, GRANTED_SUFFIX, "hull_item", 6)));
    }

    @AfterEach
    void tearDown() {
        Engrams.resetForTests();
        ModifierSources.clear();
        ItemDefinitions.clear();
        ItemModifiers.clear();
    }

    private static PoolEntry prefix(String effectName) {
        return PoolEntry.of(ModifierSlot.PREFIX, effectName, 4f, 6f, 1f);
    }

    private static PoolEntry suffix(String effectName) {
        return PoolEntry.of(ModifierSlot.SUFFIX, effectName, 4f, 6f, 1f);
    }

    private static ItemDefinition definition(String id, boolean unique, List<PoolEntry> prefixes, List<PoolEntry> suffixes) {
        return new ItemDefinition(id, ItemKind.BRIDGE, id, ItemDefinition.FALLBACK_ICON, 1f, unique, "", prefixes, suffixes, "");
    }

    private static JSONObject craftingItemRow(String id, String modifier, String itemTypes, int minTier) throws JSONException {
        return new JSONObject().put("id", id).put("name", id).put("modifier", modifier).put("item_types", itemTypes)
                .put("min_tier", String.valueOf(minTier)).put("weight", "1");
    }

    @Test
    void theCodexTableListsEveryEngramModifierForEachHullItemPart() {
        for (ItemKind kind : List.of(ItemKind.BRIDGE, ItemKind.REACTOR)) {
            assertEquals(List.of(GRANTED_PREFIX, GRANTED_SUFFIX), Engrams.CODEX_TABLE.rows(kind).stream().map(CodexModifierTable.Row::modifierId).toList());
        }
    }

    private Item common() {
        return store.add(new ItemData(BASE, 7L, List.of(RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("FLUX_CAPACITY_MULT", 5f))),
                null));
    }

    private static Engram craftingItem(String itemId) {
        return (Engram) CraftingMaterialFamilies.byItemId(itemId);
    }

    @Test
    void rerollingGivesFourModifiersWithTheGrantedOneAndAtMostTwoPerSide() {
        for (long seed = 0; seed < 40; seed++) {
            for (String craftingItemId : List.of(REVENANT, VIGIL)) {
                Item item = common();
                Engram craftingItem = craftingItem(craftingItemId);

                assertSame(item, craftingItem.use(item, new CraftingContext(store, definition -> true, Set.of()), new Random(seed)));

                List<RolledModifier> explicits = item.explicits();
                assertEquals(4, explicits.size());
                assertEquals(ItemRarity.RARE, item.rarity());
                assertTrue(explicits.stream().anyMatch(rolled -> rolled.modifierId().equals(craftingItem.modifierId())));
                assertEquals(2, explicits.stream().filter(rolled -> rolled.slot() == ModifierSlot.PREFIX).count());
                assertEquals(2, explicits.stream().filter(rolled -> rolled.slot() == ModifierSlot.SUFFIX).count());
                Set<String> effects = new HashSet<>();
                explicits.forEach(rolled -> rolled.lines().forEach(line -> assertTrue(effects.add(line.effectName()), line.effectName())));
                assertEquals(ModifierSlot.PREFIX, explicits.get(0).slot());
            }
        }
    }

    @Test
    void theGrantedModifierKeepsItsIdAndFixedValueThoughThePoolRollsTheSameEffect() {
        Item item = common();
        craftingItem(REVENANT).use(item, new CraftingContext(store, definition -> true, Set.of()), new Random(3L));
        Item reloaded = Item.create("reloaded", BASE, 7L, item.explicits());

        RolledModifier granted = reloaded.explicits().stream().filter(rolled -> rolled.lines().get(0).effectName().equals("HULL_PERCENT"))
                .findFirst().orElseThrow();
        assertEquals(GRANTED_PREFIX, granted.modifierId());
        assertEquals(15f, granted.lines().get(0).magnitude());
        assertNotNull(reloaded.explicitModifier(GRANTED_PREFIX));
    }

    @Test
    void theTuningNanoswarmRerollsTheGrantedModifiersValue() {
        Item item = withModifiers(new RolledModifier(GRANTED_SUFFIX, ModifierSlot.SUFFIX, List.of(new RolledLine("BEAM_WEAPON_RANGE_PERCENT", 20f))));
        Set<Float> rolledValues = new HashSet<>();

        assertTrue(ItemCrafting.canUse(Nanoswarm.TUNING, item, definition -> true));
        for (long seed = 0; seed < 20; seed++) {
            assertSame(item, ItemCrafting.tune(item, new Random(seed)));
            RolledModifier granted = item.explicits().get(0);
            assertEquals(GRANTED_SUFFIX, granted.modifierId());
            float magnitude = granted.lines().get(0).magnitude();
            assertTrue(magnitude >= 20f && magnitude <= 30f, "magnitude " + magnitude);
            rolledValues.add(magnitude);
        }
        assertTrue(rolledValues.size() > 1);
    }

    @Test
    void theTuningNanoswarmRefusesAFixedGrantedModifier() {
        Item item = withModifiers(new RolledModifier(GRANTED_PREFIX, ModifierSlot.PREFIX, List.of(new RolledLine("HULL_PERCENT", 15f))));

        assertFalse(ItemCrafting.canUse(Nanoswarm.TUNING, item, definition -> true));
    }

    private Item lockedWith(String effectName, ModifierSlot slot, float magnitude) {
        return store.add(new ItemData(BASE, 9L, List.of(RolledModifier.single(slot, new RolledLine(effectName, magnitude)).asImmutable()), null));
    }

    @Test
    void anEngramKeepsAFixationLockedModifierAndFillsAroundIt() {
        for (long seed = 0; seed < 40; seed++) {
            for (String craftingItemId : List.of(REVENANT, VIGIL)) {
                Item item = lockedWith("FLUX_CAPACITY_MULT", ModifierSlot.PREFIX, 5f);
                Engram craftingItem = craftingItem(craftingItemId);

                assertSame(item, craftingItem.use(item, new CraftingContext(store, definition -> true, Set.of()), new Random(seed)));

                List<RolledModifier> explicits = item.explicits();
                assertEquals(4, explicits.size());
                assertEquals(2, explicits.stream().filter(rolled -> rolled.slot() == ModifierSlot.PREFIX).count());
                RolledModifier locked = explicits.stream().filter(RolledModifier::immutable).findFirst().orElseThrow();
                assertEquals("FLUX_CAPACITY_MULT", locked.lines().get(0).effectName());
                assertEquals(5f, locked.lines().get(0).magnitude());
                assertTrue(explicits.stream().anyMatch(rolled -> rolled.modifierId().equals(craftingItem.modifierId())));
                Set<String> effects = new HashSet<>();
                explicits.forEach(rolled -> rolled.lines().forEach(line -> assertTrue(effects.add(line.effectName()), line.effectName())));
            }
        }
    }

    @Test
    void anEngramRefusesAnItemWhoseLockedModifierRollsItsOwnEffect() {
        Item item = lockedWith("HULL_PERCENT", ModifierSlot.PREFIX, 5f);
        CraftingContext context = new CraftingContext(store, definition -> true, Set.of());

        assertFalse(craftingItem(REVENANT).canUse(item, context));
        assertEquals(Engram.LOCKED_CLASH_KEY, craftingItem(REVENANT).refusalNoticeKey(item));
        assertTrue(craftingItem(VIGIL).canUse(item, context));
        assertNull(craftingItem(VIGIL).refusalNoticeKey(item));
    }

    @Test
    void corruptingAroundALockedReservedModifierNeverAddsItsOrdinaryTwin() {
        for (long seed = 0; seed < 60; seed++) {
            Item item = common();
            craftingItem(REVENANT).use(item, new CraftingContext(store, definition -> true, Set.of()), new Random(seed));
            List<RolledModifier> locked = new java.util.ArrayList<>(item.explicits());
            locked.replaceAll(rolled -> rolled.modifierId().equals(GRANTED_PREFIX) ? rolled.asImmutable() : rolled);
            item.replaceExplicits(locked);

            assertNotNull(ItemCrafting.randomiseModifiers(store, item, new Random(seed + 100L), definition -> true));

            long hullLines = item.explicits().stream().flatMap(rolled -> rolled.lines().stream())
                    .filter(line -> line.effectName().equals("HULL_PERCENT")).count();
            assertEquals(1, hullLines);
            assertTrue(item.explicits().stream().anyMatch(rolled -> rolled.immutable() && rolled.modifierId().equals(GRANTED_PREFIX)));
        }
    }

    @Test
    void theStarChartsDomainOffersItsEngramsThroughTheEngramTray() {
        assertTrue(new exiledsector.charts.StarChartsDomain().hullCraftingBenchTrays().contains(exiledsector.ui.socket.EngramTray.INSTANCE));
    }

    @Test
    void laterCraftingNeverAddsASecondModifierOfTheGrantedEffect() {
        Item item = common();
        craftingItem(REVENANT).use(item, new CraftingContext(store, definition -> true, Set.of()), new Random(5L));
        List<RolledModifier> withoutOtherPrefix = new java.util.ArrayList<>(item.explicits());
        withoutOtherPrefix.removeIf(rolled -> rolled.slot() == ModifierSlot.PREFIX && !rolled.modifierId().equals(GRANTED_PREFIX));

        List<List<PoolEntry>> open = AffixLayout.openSides(item.definition(), withoutOtherPrefix);

        assertTrue(open.stream().flatMap(List::stream).noneMatch(entry -> entry.effectName().equals("HULL_PERCENT")));
        assertTrue(open.stream().flatMap(List::stream).anyMatch(entry -> entry.effectName().equals("FLUX_CAPACITY_MULT")));
    }

    @Test
    void onlyNonUniqueItemsOfATakenTypeCanBeRerolled() {
        Item relic = store.add(new ItemData(RELIC, 1L));
        CraftingContext context = new CraftingContext(store, definition -> true, Set.of());

        assertFalse(craftingItem(REVENANT).canUse(relic, context));
        assertTrue(craftingItem(REVENANT).canUse(common(), context));
        assertFalse(craftingItem(REVENANT).appliesTo(ItemType.STAR_CHART));
    }

    private Item withModifiers(RolledModifier... modifiers) {
        return store.add(new ItemData(BASE, 11L, List.of(modifiers), null));
    }

    private static RolledModifier rolled(ModifierSlot slot, String effectName, float magnitude) {
        return RolledModifier.single(slot, new RolledLine(effectName, magnitude));
    }

    private static List<RolledModifier> onSide(Item item, ModifierSlot slot) {
        return item.explicits().stream().filter(rolled -> rolled.slot() == slot).toList();
    }

    @Test
    void anInhibitedSideKeepsItsModifiersWhileTheOtherSideRerollsAroundTheEngram() {
        for (long seed = 0; seed < 40; seed++) {
            RolledModifier armor = rolled(ModifierSlot.SUFFIX, "ARMOR_PERCENT", 5f);
            RolledModifier hull = rolled(ModifierSlot.SUFFIX, "HULL_MULT", 5f);
            Item item = withModifiers(rolled(ModifierSlot.PREFIX, "FLUX_CAPACITY_MULT", 5f), armor, hull);
            CraftingContext context = new CraftingContext(store, definition -> true, Set.of(ModifierSlot.SUFFIX));

            assertSame(item, craftingItem(REVENANT).use(item, context, new Random(seed)));

            assertEquals(List.of(armor, hull), onSide(item, ModifierSlot.SUFFIX));
            assertEquals(2, onSide(item, ModifierSlot.PREFIX).size());
            assertTrue(item.explicits().stream().anyMatch(rolled -> rolled.modifierId().equals(GRANTED_PREFIX)));
        }
    }

    @Test
    void anInhibitedSideWithOneModifierGainsASecond() {
        for (long seed = 0; seed < 40; seed++) {
            RolledModifier armor = rolled(ModifierSlot.SUFFIX, "ARMOR_PERCENT", 5f);
            Item item = withModifiers(armor);
            CraftingContext context = new CraftingContext(store, definition -> true, Set.of(ModifierSlot.SUFFIX));

            craftingItem(REVENANT).use(item, context, new Random(seed));

            assertEquals(4, item.explicits().size());
            assertEquals(2, onSide(item, ModifierSlot.SUFFIX).size());
            assertTrue(onSide(item, ModifierSlot.SUFFIX).contains(armor));
            assertEquals(2, onSide(item, ModifierSlot.PREFIX).size());
        }
    }

    @Test
    void thePrefixInhibitorKeepsPrefixesForASuffixEngram() {
        for (long seed = 0; seed < 40; seed++) {
            RolledModifier capacity = rolled(ModifierSlot.PREFIX, "FLUX_CAPACITY_MULT", 5f);
            RolledModifier dissipation = rolled(ModifierSlot.PREFIX, "FLUX_DISSIPATION_MULT", 5f);
            Item item = withModifiers(capacity, dissipation, rolled(ModifierSlot.SUFFIX, "ARMOR_PERCENT", 5f));
            CraftingContext context = new CraftingContext(store, definition -> true, Set.of(ModifierSlot.PREFIX));

            craftingItem(VIGIL).use(item, context, new Random(seed));

            assertEquals(List.of(capacity, dissipation), onSide(item, ModifierSlot.PREFIX));
            assertEquals(2, onSide(item, ModifierSlot.SUFFIX).size());
            assertTrue(item.explicits().stream().anyMatch(rolled -> rolled.modifierId().equals(GRANTED_SUFFIX)));
        }
    }

    @Test
    void anEngramIsRefusedWhenTheInhibitedSideHasNoRoomOrSharesItsEffect() {
        Item fullPrefixes = withModifiers(rolled(ModifierSlot.PREFIX, "FLUX_CAPACITY_MULT", 5f), rolled(ModifierSlot.PREFIX, "FLUX_DISSIPATION_MULT", 5f));
        Item sameEffect = withModifiers(rolled(ModifierSlot.SUFFIX, "BEAM_WEAPON_RANGE_PERCENT", 5f));
        CraftingContext prefixInhibitor = new CraftingContext(store, definition -> true, Set.of(ModifierSlot.PREFIX));
        CraftingContext suffixInhibitor = new CraftingContext(store, definition -> true, Set.of(ModifierSlot.SUFFIX));

        assertFalse(craftingItem(REVENANT).canUse(fullPrefixes, prefixInhibitor));
        assertTrue(craftingItem(REVENANT).canUse(common(), prefixInhibitor));
        assertFalse(craftingItem(VIGIL).canUse(sameEffect, suffixInhibitor));
        assertTrue(craftingItem(VIGIL).canUse(sameEffect, prefixInhibitor));
    }

    @Test
    void anInhibitorIsSpentOnlyWhenItsSideHasSomethingToKeep() {
        Item withSuffix = withModifiers(rolled(ModifierSlot.PREFIX, "FLUX_CAPACITY_MULT", 5f), rolled(ModifierSlot.SUFFIX, "ARMOR_PERCENT", 5f));

        assertEquals(Set.of(CraftingInhibitor.SUFFIX), ItemCrafting.inhibitorsSpentBy(craftingItem(REVENANT), withSuffix, List.of(CraftingInhibitor.SUFFIX)));
        assertEquals(Set.of(), ItemCrafting.inhibitorsSpentBy(craftingItem(REVENANT), common(), List.of(CraftingInhibitor.SUFFIX)));
    }

    @Test
    void theCraftingItemsAreNotInTheCraftingDropTableAndReserveTheirModifiers() throws Exception {
        CraftingDrops.register(ProjectFiles.csvRows(CraftingDrops.DATA_PATH));
        try {
            assertTrue(CraftingDrops.covers(Nanoswarm.AUGMENTATION.itemId()));
            assertFalse(CraftingDrops.covers(craftingItem(REVENANT).itemId()));
        } finally {
            CraftingDrops.clear();
        }
        assertFalse(craftingItem(REVENANT).growable());
        assertTrue(ModifierSources.isReserved(GRANTED_PREFIX));
        assertEquals(VIGIL, ModifierSources.owner(GRANTED_SUFFIX));
        assertEquals(Set.copyOf(ItemKind.sectionItemTypes()), ModifierSources.parts(GRANTED_SUFFIX));
    }

    @Test
    void aCraftingItemDropsOnlyFromItsMinimumTier() {
        for (long seed = 0; seed < 20; seed++) {
            assertEquals(REVENANT, Engrams.pick(1, new Random(seed)).itemId());
        }
        Set<String> picked = new HashSet<>();
        Random random = new Random(11L);
        for (int draw = 0; draw < 40; draw++) {
            picked.add(Engrams.pick(6, random).itemId());
        }
        assertEquals(Set.of(REVENANT, VIGIL), picked);
    }

    @Test
    void rowsWithAnUnknownModifierOrNoTakenItemTypeAreSkipped() throws Exception {
        List<String> problems = Engrams.register(new JSONArray()
                .put(craftingItemRow("exiledSector_test_missing", "NOT_A_MODIFIER", "hull_item", 1))
                .put(craftingItemRow("exiledSector_test_chart", GRANTED_PREFIX, "star_chart", 1))
                .put(craftingItemRow(REVENANT, GRANTED_PREFIX, "hull_item", 1)));

        assertEquals(1, Engrams.all().size());
        assertNull(CraftingMaterialFamilies.byItemId("exiledSector_test_missing"));
        assertFalse(ModifierSources.isReserved(GRANTED_SUFFIX));
        assertFalse(problems.isEmpty());
    }

    @Test
    void theIntegrityCheckRejectsAPoolThatListsAReservedModifier() throws Exception {
        ItemDataIntegrity integrity = new ItemDataIntegrity();
        integrity.checkModifiers(new JSONArray().put(HullItemRows.modifierRow(GRANTED_PREFIX, "prefix", "HULL_PERCENT:15:15", "Revenant"))
                .put(HullItemRows.modifierRow("ARMOR_PERCENT", "suffix", "ARMOR_PERCENT:6:9", "Plated")), ItemModifiers.dataPath());
        integrity.checkDefinitions(new JSONArray().put(HullItemRows.row("pooled", "bridge", "@" + GRANTED_PREFIX, "@ARMOR_PERCENT")),
                "hull_items.csv", ItemType.HULL_ITEM);
        Engrams.checkRows(integrity, new JSONArray().put(craftingItemRow(REVENANT, GRANTED_PREFIX, "hull_item", 1))
                .put(craftingItemRow(VIGIL, "NOT_A_MODIFIER", "hull_item", 1)), Engrams.PATH);

        List<String> errors = integrity.finish().stream().filter(violation -> violation.severity() == ItemDataIntegrity.Severity.ERROR)
                .map(ItemDataIntegrity.Violation::message).toList();
        assertEquals(2, errors.size(), errors.toString());
        assertTrue(errors.stream().anyMatch(message -> message.contains("no item pool")));
        assertTrue(errors.stream().anyMatch(message -> message.contains("NOT_A_MODIFIER")));
    }

    @Test
    void theDataCheckRefusesAnEngramIdUsedTwice() throws Exception {
        ItemDataIntegrity integrity = new ItemDataIntegrity();
        integrity.checkModifiers(new JSONArray().put(HullItemRows.modifierRow(GRANTED_PREFIX, "prefix", "HULL_PERCENT:15:15", "Revenant")),
                ItemModifiers.dataPath());
        Engrams.checkRows(integrity, new JSONArray().put(craftingItemRow(REVENANT, GRANTED_PREFIX, "hull_item", 1))
                .put(craftingItemRow(REVENANT, GRANTED_PREFIX, "hull_item", 1)), Engrams.PATH);

        List<String> messages = integrity.violations().stream().map(ItemDataIntegrity.Violation::message).toList();
        assertTrue(messages.contains("id " + REVENANT + " is already used on line 2"), messages.toString());
    }

    @Test
    void theTooltipNamesTheModifierAndListsItsLines() {
        Engram revenant = craftingItem(REVENANT);

        assertEquals(1, revenant.grantedLines().size());
        assertTrue(revenant.grantedLines().get(0).plain().contains("15"));
        assertTrue(revenant.description().plain().contains("Revenant"));
        assertEquals(Engram.DEFAULT_COLOR, revenant.color());
    }
}
