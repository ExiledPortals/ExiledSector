package exiledsector.items.crafting;

import exiledsector.TestCsv;
import exiledsector.i18n.EnglishCatalogueExtension;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemKind;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.TestCraftingMaterials;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierSources;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.tags.ThemeTagsExtension;
import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({ThemeTagsExtension.class, EnglishCatalogueExtension.class})
class InfusedCraftTest {

    private static final String PLATE = "infused_plate";
    private static final String RELIC = "infused_relic";
    private static final String FLUX = "T_FLUX";
    private static final String HULL = "T_HULL";
    private static final String WEAPON = "T_WEAPON";
    private static final String KINETIC = "T_KINETIC";
    private static final String HIGH_EXPLOSIVE = "T_HIGH_EXPLOSIVE";
    private static final String SHIELD = "T_SHIELD";
    private static final String ARMOR = "T_ARMOR";
    private static final String BIOME = "T_BIOME";
    private static final int SEEDS = 60;
    private static final String FEEDSTOCK = "test_feedstock";
    private static final int COST = 10;
    private static final String RESHAPING = CraftCost.reshapingId();
    private static final String BOTH_CRAFTS = FEEDSTOCK + ",10,10";
    private static final String COSTS = String.join("\n", "tag,feedstock,reforge_with_tag,add_and_remove",
            "weapon," + BOTH_CRAFTS, "flux," + BOTH_CRAFTS, "armour," + BOTH_CRAFTS, "front_shield," + BOTH_CRAFTS);

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(modifierRow(FLUX, "prefix", "FLUX_CAPACITY_MULT:4:6", "flux"))
                .put(modifierRow(HULL, "prefix", "HULL_MULT:4:6", "hull").put(ItemModifiers.EXCLUSIVE_GROUPS_COLUMN, "plating"))
                .put(modifierRow(WEAPON, "prefix", "BALLISTIC_WEAPON_DAMAGE_PERCENT:5:10", "ballistic;damage"))
                .put(modifierRow(KINETIC, "suffix", "KINETIC_DAMAGE_TAKEN_PERCENT:-6:-4", "kinetic;damage_taken"))
                .put(modifierRow(HIGH_EXPLOSIVE, "suffix", "HIGH_EXPLOSIVE_DAMAGE_TAKEN_PERCENT:-12:-8", "high_explosive;damage_taken"))
                .put(modifierRow(SHIELD, "suffix", "SHIELD_DAMAGE_TAKEN_MULT:-15:-10", "front_shield"))
                .put(modifierRow(ARMOR, "suffix", "ARMOR_PERCENT:6:9", "armour").put(ItemModifiers.EXCLUSIVE_GROUPS_COLUMN, "plating"))
                .put(modifierRow(BIOME, "suffix", "FRAGMENTATION_DAMAGE_TAKEN_PERCENT:-6:-4", "fragmentation;damage_taken")));
        TestItemRows.register(new JSONArray()
                .put(definitionRow(PLATE, "@T_FLUX; @T_HULL; @T_WEAPON", "@T_KINETIC; @T_HIGH_EXPLOSIVE; @T_SHIELD; @T_ARMOR"))
                .put(HullItemRows.uniqueRow(RELIC, "armor_plating", "FLUX_CAPACITY_MULT:4:6; KINETIC_DAMAGE_TAKEN_PERCENT:-6:-4")));
        ModifierSources.reserve(BIOME, "biome:test", Set.of(ItemKind.ARMOR_PLATING));
        TestCsv.load(InfusedCraftCosts.TAG_COLUMN, InfusedCraftCosts.dataPath(), CDL.toJSONArray(COSTS), InfusedCraftCosts::load);
    }

    private static JSONObject modifierRow(String id, String affix, String lines, String tags) throws Exception {
        return new JSONObject().put("id", id).put("affix", affix).put("scopes", "hull_item").put("lines", lines).put("name", id).put("tags", tags);
    }

    private static JSONObject definitionRow(String id, String prefixes, String suffixes) throws Exception {
        return HullItemRows.row(id, "armor_plating", prefixes, suffixes);
    }

    private static RolledModifier rolled(String modifierId, float magnitude) {
        Modifier modifier = ItemModifiers.get(modifierId);
        return new RolledModifier(modifierId, modifier.slot(), List.of(new RolledLine(modifier.line().effectName(), magnitude)));
    }

    private static Item plate(RolledModifier... modifiers) {
        return Item.create("plate", PLATE, 7L, List.of(modifiers));
    }

    private static List<String> ids(Item item) {
        return item.explicits().stream().map(RolledModifier::modifierId).toList();
    }

    private static String refusal(InfusedCraft craft, Item item, String tag) {
        return refusal(craft, item, tag, Set.of());
    }

    private static String refusal(InfusedCraft craft, Item item, String tag, Set<CraftingInhibitor> inhibitors) {
        return craft.verdict(item, tag, inhibitors).refusalKey();
    }

    /*
     * @sps infused-test.craft-unrestricted
     * @what Try a seeded, tag-specific craft with no inhibitors.
     * @params craft - Infused crafting operation under test.
     * @params item - Item whose modifiers may change.
     * @params tag - Theme selected for the craft.
     * @params seed - Seed for the modifier roll.
     * @returns False on refusal, otherwise the result of changing modifiers.
     * @sideEffects An allowed craft can modify the item.
     */
    private static boolean craft(InfusedCraft craft, Item item, String tag, long seed) {
        return craft(craft, item, tag, Set.of(), seed);
    }

    private static boolean craft(InfusedCraft craft, Item item, String tag, Set<CraftingInhibitor> inhibitors, long seed) {
        HullItemCraft tagged = craft.forTag(tag);
        return tagged.verdict(item, inhibitors).allowed() && tagged.changeModifiers(item, inhibitors, new Random(seed));
    }

    private static List<RolledModifier> slot(Item item, ModifierSlot side) {
        return item.explicits().stream().filter(rolled -> rolled.slot() == side).toList();
    }

    @Test
    void theReforgeKeepsImmutableAndReservedModifiers() {
        for (long seed = 0; seed < SEEDS; seed++) {
            Item item = plate(rolled(FLUX, 5f).asImmutable(), rolled(HULL, 5f), rolled(BIOME, -5f));
            assertTrue(craft(InfusedCraft.REFORGE_WITH_TAG, item, "armour", seed), "seed " + seed);
            assertTrue(item.explicits().contains(rolled(FLUX, 5f).asImmutable()), "seed " + seed);
            assertTrue(item.explicits().contains(rolled(BIOME, -5f)), "seed " + seed);
            assertTrue(item.explicits().size() >= 3, "seed " + seed);
        }
    }

    @Test
    void emptyMirroredCorruptedAndUnofferedCraftsAreRefused() {
        Item corrupted = plate(rolled(FLUX, 5f));
        corrupted.corrupt(CorruptionOutcome.NOTHING);
        Item mirrored = plate(rolled(FLUX, 5f)).mirrorAs("copy");

        for (InfusedCraft craft : InfusedCraft.values()) {
            assertEquals(InfusedCraft.REFUSAL_PREFIX + "loadFirst", refusal(craft, null, "kinetic"), craft.id());
            assertEquals(InfusedCraft.REFUSAL_PREFIX + "corrupted", refusal(craft, corrupted, "kinetic"), craft.id());
            assertEquals(InfusedCraft.REFUSAL_PREFIX + "mirrored", refusal(craft, mirrored, "kinetic"), craft.id());
            assertEquals(InfusedCraft.REFUSAL_PREFIX + "tag", refusal(craft, plate(rolled(FLUX, 5f)), "low_tech"), craft.id());
        }
        assertFalse(craft(InfusedCraft.REFORGE_WITH_TAG, corrupted, "flux", 1L));
        assertEquals(List.of(rolled(FLUX, 5f)), corrupted.explicits());
    }

    @Test
    void usingACraftTakesItsFeedstockOnlyWhenItRuns() {
        CraftingMaterials materials = TestCraftingMaterials.stored(new HashMap<>(Map.of(FEEDSTOCK, COST + 5, RESHAPING, 3)));

        assertEquals(Optional.empty(), use(InfusedCraft.REFORGE_WITH_TAG, null, "weapon", materials, Set.of()));
        assertEquals(COST + 5, materials.count(FEEDSTOCK));
        assertEquals(3, materials.count(RESHAPING));

        assertEquals(Optional.of(Set.of()), use(InfusedCraft.REFORGE_WITH_TAG, plate(rolled(FLUX, 5f)), "weapon", materials, Set.of()));
        assertEquals(5, materials.count(FEEDSTOCK));
        assertEquals(3 - InfusedCraft.REFORGE_WITH_TAG.reshapingCost(), materials.count(RESHAPING));
        assertFalse(InfusedCraft.REFORGE_WITH_TAG.forTag("weapon").canAfford(materials));
        assertEquals(Optional.empty(), use(InfusedCraft.REFORGE_WITH_TAG, plate(rolled(FLUX, 5f)), "weapon", materials, Set.of()));
    }

    private static Optional<Set<CraftingInhibitor>> use(InfusedCraft craft, Item item, String tag, CraftingMaterials materials,
                                                        Set<CraftingInhibitor> inhibitors) {
        return craft.forTag(tag).use(item, materials, inhibitors, new Random(1L));
    }

    @Test
    void bothInhibitorsBlockTheExchangeWithoutSpendingAnything() {
        Set<CraftingInhibitor> both = Set.of(CraftingInhibitor.PREFIX, CraftingInhibitor.SUFFIX);
        Item item = plate(rolled(HULL, 5f), rolled(KINETIC, -5f));
        CraftingMaterials materials = TestCraftingMaterials.stored(new HashMap<>(Map.of(FEEDSTOCK, COST,
                CraftingInhibitor.PREFIX.itemId(), 1, CraftingInhibitor.SUFFIX.itemId(), 1)));

        assertEquals(InfusedCraft.REFUSAL_PREFIX + "inhibited", refusal(InfusedCraft.ADD_AND_REMOVE, item, "weapon", both));
        assertEquals(Optional.empty(), use(InfusedCraft.ADD_AND_REMOVE, item, "weapon", materials, both));
        assertEquals(List.of(HULL, KINETIC), ids(item));
        assertEquals(COST, materials.count(FEEDSTOCK));
        assertEquals(1, materials.count(CraftingInhibitor.PREFIX.itemId()));
    }
}
