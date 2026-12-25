package exiledsector.items.modifier;

import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.ItemCodec;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemTraits;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypes;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.name.ItemNames;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.modifiers.TierRange;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemRollGoldenTest {

    private static final int SEEDS = 48;
    private static final String CHART_WITH_MINIMUM_TIER = "minimum_tier_chart";
    private static final int CHART_MINIMUM_TIER = 5;
    private static final AffixLayout.Limits HULL_DROP_LIMITS = new AffixLayout.Limits(2, 2, AffixLayout.MAX_PER_SIDE, List.of(0.64f));
    private static final AffixLayout.Limits CHART_LIMITS = new AffixLayout.Limits(2, 6, 3, List.of(0.2f, 0.25f, 0.2f, 0.15f, 0.1f));
    private static final List<Integer> TIERS = List.of(1, 4, 5, 9);
    private static final List<Float> RARITIES = List.of(0f, 0.5f, 1f, 2f, 4f);
    private static final List<Integer> MODIFIER_COUNTS = List.of(1, 2, 3, 4, 5);

    private static final List<PoolEntry> PREFIXES = List.of(
            PoolEntry.of(ModifierSlot.PREFIX, "FLUX_CAPACITY_MULT", 4f, 6f, 1f),
            PoolEntry.of(ModifierSlot.PREFIX, "FLUX_DISSIPATION_MULT", 4f, 6f, 2f),
            new PoolEntry(Modifier.single(ModifierSlot.PREFIX, ModifierLine.range("BEAM_WEAPON_DAMAGE_PERCENT", 10f, 15f)), 1f, TierRange.atLeast(5)),
            PoolEntry.of(ModifierSlot.PREFIX, "ARMOR_FLAT", 20f, 40f, 3f));
    private static final List<PoolEntry> SUFFIXES = List.of(
            PoolEntry.of(ModifierSlot.SUFFIX, "HULL_MULT", 4f, 6f, 1f),
            PoolEntry.of(ModifierSlot.SUFFIX, "ARMOR_PERCENT", 6f, 9f, 1.5f),
            new PoolEntry(Modifier.single(ModifierSlot.SUFFIX, ModifierLine.range("SHIELD_DAMAGE_TAKEN_MULT", -15f, -10f)), 1f, TierRange.between(1, 4)),
            PoolEntry.of(ModifierSlot.SUFFIX, "HULL_PERCENT", 5f, 10f, 2f));

    private static final ItemDefinition SUBROUTINE = golden("golden_chip", "Chip", PREFIXES, SUFFIXES).kind(HullItemType.SUBROUTINE).build();
    private static final ItemDefinition HULL_ITEM = golden("golden_plate", "Plate", PREFIXES, SUFFIXES).kind(HullItemType.ARMOR_PLATING).build();
    private static final ItemDefinition UNIQUE = goldenUnique("golden_relic", "Relic", PREFIXES.subList(0, 2), SUFFIXES.subList(0, 2))
            .kind(HullItemType.REACTOR).build();
    private static final ItemDefinition KEEPS_ONE = goldenUnique("golden_one_of", "One Of", PREFIXES, SUFFIXES).kind(HullItemType.BRIDGE)
            .mechanic(ItemDefinition.ONE_OF_MECHANIC).build();
    private static final ItemDefinition CHART = chart("golden_chart");
    private static final ItemDefinition CHART_FROM_TIER_FIVE = chart(CHART_WITH_MINIMUM_TIER);
    private static final List<ItemDefinition> DEFINITIONS = List.of(SUBROUTINE, HULL_ITEM, UNIQUE, KEEPS_ONE, CHART, CHART_FROM_TIER_FIVE);

    private interface ModifierRoll {
        List<RolledModifier> roll(ItemDefinition definition, long seed);
    }

    private interface DataRoll {
        ItemData roll(ItemDefinition definition, long seed);
    }

    private static TestItemDefinition golden(String definitionId, String name, List<PoolEntry> prefixes, List<PoolEntry> suffixes) {
        return TestItemDefinition.definition(definitionId).name(name).prefixes(prefixes).suffixes(suffixes);
    }

    private static TestItemDefinition goldenUnique(String definitionId, String name, List<PoolEntry> prefixes, List<PoolEntry> suffixes) {
        List<PoolEntry> uniqueModifiers = new ArrayList<>();
        for (PoolEntry entry : prefixes) {
            uniqueModifiers.add(inUniqueSlot(entry));
        }
        for (PoolEntry entry : suffixes) {
            uniqueModifiers.add(inUniqueSlot(entry));
        }
        return TestItemDefinition.definition(definitionId).name(name).unique().uniqueModifiers(uniqueModifiers);
    }

    private static PoolEntry inUniqueSlot(PoolEntry entry) {
        Modifier modifier = entry.modifier();
        return new PoolEntry(new Modifier(modifier.id(), ModifierSlot.UNIQUE, modifier.lines(), modifier.tags(), modifier.tagless()), entry.weight(),
                entry.tiers());
    }

    private static ItemDefinition chart(String definitionId) {
        return golden(definitionId, "Chart", PREFIXES, SUFFIXES).type(ItemType.STAR_CHART).build();
    }

    @BeforeEach
    void registerTypes() throws JSONException {
        ItemTypes.register(new BasicItemTypeSupport(HullItemType.sections(), Item.class, "golden.HullItem", UnresolvedItem::new, null) {
            @Override
            public AffixLayout.Limits dropLimits(ItemDefinition definition) {
                return HULL_DROP_LIMITS;
            }
        });
        ItemTypes.register(new BasicItemTypeSupport(ItemType.STAR_CHART, Item.class, "golden.StarChart", UnresolvedItem::new, null) {
            @Override
            public boolean tiered() {
                return true;
            }

            @Override
            public AffixLayout.Limits affixLimits(ItemDefinition definition) {
                return CHART_LIMITS;
            }

            @Override
            public int lowestTier(String definitionId) {
                return CHART_WITH_MINIMUM_TIER.equals(definitionId) ? CHART_MINIMUM_TIER : ItemTraits.LOWEST_TIER;
            }

            @Override
            public int rolledTier(String definitionId, int tier) {
                return Math.max(lowestTier(definitionId), tier);
            }

            @Override
            public ItemTraits traitsAtTier(ItemDefinition definition, long seed, int tier) {
                return new ItemTraits(tier, 0, null, List.of(RolledModifier.single(ModifierSlot.IMPLICIT, new RolledLine("HULL_MULT", seed % 7))));
            }
        });
        ItemNames.registerWords(new JSONObject().put(SUBROUTINE.id(), new JSONObject().put("style", "codename")
                .put("first", new JSONArray().put("Iron").put("Ash").put("Vane")).put("second", new JSONArray().put("Wake").put("Spire").put("Gale"))
                .put("models", new JSONArray().put("Mk I").put("Mk II"))));
        ItemNames.useTypeWords(ItemType.HULL_ITEM, new ItemNames.NameWords(ItemNames.Style.PRODUCT, List.of("Kite", "Lance"),
                List.of("Works", "Yards"), List.of("A", "B", "C")));
        ItemDefinitions.register(DEFINITIONS);
    }

    static Stream<Arguments> goldens() {
        return Stream.of(
                golden("a plain roll", () -> modifierRolls((definition, seed) -> ItemRoller.roll(definition, seed)), "aedbf0cf422a2545db1b4221"),
                golden("a roll at a raw tier", () -> over(TIERS, tier -> modifierRolls((definition, seed) ->
                        ItemRoller.rollResolved(definition, seed, ItemRoll.atTier(tier)))), "1970a42e567709f1afcac6cc"),
                golden("a roll at a tier", () -> over(TIERS, tier -> modifierRolls((definition, seed) ->
                        ItemRoller.roll(definition, seed, ItemRoll.atTier(tier)))), "021552fa379fe51a235ef488"),
                golden("a roll at a rarity with drop limits", () -> over(RARITIES, rarity -> modifierRolls((definition, seed) ->
                        ItemRoller.roll(definition, seed, ItemRoll.dropAtRarity(rarity)))), "4a667735514756f85348a90d"),
                golden("a roll at a tier and rarity with affix limits", () -> over(TIERS, tier -> over(RARITIES, rarity -> modifierRolls((definition, seed) ->
                        ItemRoller.roll(definition, seed, rollAt(tier, rarity))))), "1ab31bdde0386b522c99f417"),
                golden("a roll with a modifier count", () -> over(MODIFIER_COUNTS, modifierCount -> modifierRolls((definition, seed) ->
                        ItemRoller.roll(definition, seed, ItemRoll.withModifierCount(modifierCount)))), "9c812b3e29436416abf5c104"),
                golden("a roll past the limits", () -> over(TIERS, tier -> over(List.of(4, 6), modifierCount -> over(List.of(2, 3), maxPerSide ->
                        modifierRolls((definition, seed) -> ItemRoller.rollPastLimits(definition, seed, tier, modifierCount, maxPerSide))))),
                        "6df57dd0fc3ea6495c754b9c"),
                golden("a plain item", () -> itemRolls((definition, seed) -> ItemData.rolled(definition, seed)), "868dc25adf490f823d1cd7d0"),
                golden("an item at a rarity with drop limits", () -> over(RARITIES, rarity -> itemRolls((definition, seed) ->
                        ItemData.rolled(definition, seed, ItemRoll.dropAtRarity(rarity)))), "4b863322f3860c575741e56d"),
                golden("an item with a modifier count", () -> over(MODIFIER_COUNTS, modifierCount -> itemRolls((definition, seed) ->
                        ItemData.rolled(definition, seed, ItemRoll.withModifierCount(modifierCount)))), "fdb8d0b42b1f650ad7a5b843"),
                golden("an item at a tier", () -> over(TIERS, tier -> itemRolls((definition, seed) ->
                        ItemData.rolled(definition, seed, ItemRoll.atTier(tier)))), "fabd80c0ecae463e6ebd2413"),
                golden("an item at a tier and rarity with affix limits", () -> over(TIERS, tier -> over(RARITIES, rarity -> itemRolls((definition, seed) ->
                        ItemData.rolled(definition, seed, rollAt(tier, rarity))))), "42a026be7671d6098a7b74ca"),
                golden("a saved item without modifiers rerolling them from its seed", () -> itemRolls((definition, seed) ->
                                ItemData.of(new ItemData(definition.id(), seed).preview()))
                        .append(over(TIERS, tier -> itemRolls((definition, seed) ->
                                ItemData.of(new ItemData(definition.id(), seed, null, null, ItemTraits.ofTier(tier)).preview())))),
                        "7751fa013a99fd436f509d3d"));
    }

    private static Arguments golden(String name, Supplier<CharSequence> rolls, String expectedDigest) {
        return Arguments.of(name, rolls, expectedDigest);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("goldens")
    void staysSeedIdentical(String name, Supplier<CharSequence> rolls, String expectedDigest) {
        assertEquals(expectedDigest, digest(rolls.get()));
    }

    @Test
    void seedSevenRollsTheSameModifiersNamesAndTraits() {
        String plainPlate = "golden_plate#7>P=FLUX_DISSIPATION_MULT:5;P=ARMOR_FLAT:35;S=HULL_PERCENT:7;S=ARMOR_PERCENT:6"
                + " | FrozenName[null, null, Kite, Works, null, null, product] | none";
        String tierFiveChart = "minimum_tier_chart#7>P=FLUX_DISSIPATION_MULT:5;P=ARMOR_FLAT:35;P=BEAM_WEAPON_DAMAGE_PERCENT:12;S=ARMOR_PERCENT:6;S=HULL_PERCENT:5;S=HULL_MULT:6"
                + " | null | tier 5 quantity 0 corruption null implicits I=HULL_MULT:0";

        assertEquals("P=FLUX_DISSIPATION_MULT:5;P=ARMOR_FLAT:35;S=HULL_PERCENT:7;S=ARMOR_PERCENT:6", modifiers(ItemRoller.roll(SUBROUTINE, 7L)));
        assertEquals(plainPlate, item(ItemData.rolled(HULL_ITEM, 7L)));
        assertEquals(tierFiveChart, item(ItemData.rolled(CHART_FROM_TIER_FIVE, 7L)));
        assertEquals("golden_plate#7>P=FLUX_DISSIPATION_MULT:5;S=HULL_PERCENT:8"
                + " | FrozenName[FLUX_DISSIPATION_MULT, HULL_PERCENT, null, null, null, null] | none", item(ItemData.rolled(HULL_ITEM, 7L, ItemRoll.withModifierCount(2))));
        assertEquals("golden_chart#7>P=FLUX_DISSIPATION_MULT:5;P=ARMOR_FLAT:35;P=BEAM_WEAPON_DAMAGE_PERCENT:12;S=ARMOR_PERCENT:6;S=HULL_PERCENT:5;S=HULL_MULT:6"
                + " | null | none", item(ItemData.rolled(CHART, 7L, ItemRoll.withModifierCount(2))));
        assertEquals(tierFiveChart, item(ItemData.rolled(CHART_FROM_TIER_FIVE, 7L, ItemRoll.atTier(1))));
        assertEquals(plainPlate, item(ItemData.rolled(HULL_ITEM, 7L, rollAt(5, 4f))));
    }

    @Test
    void aSavedItemRerollsTheModifiersItWasRolledWith() {
        for (ItemDefinition definition : DEFINITIONS) {
            for (long seed = 0; seed < SEEDS; seed++) {
                ItemData plain = ItemData.rolled(definition, seed);
                assertEquals(modifiers(plain.explicits()), modifiers(new ItemData(definition.id(), seed).preview().explicits()), definition.id() + " " + seed);
                for (int tier : TIERS) {
                    ItemData tiered = ItemData.rolled(definition, seed, ItemRoll.atTier(tier));
                    if (tiered.traits() != null) {
                        List<RolledModifier> rerolled = new ItemData(definition.id(), seed, null, null, ItemTraits.ofTier(tiered.traits().tier())).preview().explicits();
                        assertEquals(modifiers(tiered.explicits()), modifiers(rerolled), definition.id() + " " + seed + " tier " + tier);
                    }
                }
            }
        }
    }

    private static StringBuilder modifierRolls(ModifierRoll roll) {
        StringBuilder rolls = new StringBuilder();
        for (ItemDefinition definition : DEFINITIONS) {
            for (long seed = 0; seed < SEEDS; seed++) {
                rolls.append(definition.id()).append('#').append(seed).append('>').append(modifiers(roll.roll(definition, seed))).append('\n');
            }
        }
        return rolls;
    }

    private static StringBuilder itemRolls(DataRoll roll) {
        StringBuilder rolls = new StringBuilder();
        for (ItemDefinition definition : DEFINITIONS) {
            for (long seed = 0; seed < SEEDS; seed++) {
                rolls.append(item(roll.roll(definition, seed))).append('\n');
            }
        }
        return rolls;
    }

    private static <T> StringBuilder over(List<T> values, Function<T, CharSequence> rolls) {
        StringBuilder joined = new StringBuilder();
        for (T value : values) {
            joined.append(rolls.apply(value));
        }
        return joined;
    }

    private static String modifiers(List<RolledModifier> modifiers) {
        return modifiers == null ? "null" : ItemCodec.modifiers(modifiers);
    }

    private static String item(ItemData item) {
        ItemTraits traits = item.traits();
        String traitsText = traits == null ? "none" : "tier " + traits.tier() + " quantity " + traits.quantity() + " corruption " + traits.corruption()
                + " implicits " + modifiers(traits.implicits()) + (traits.mirrored() ? " mirrored" : "");
        return item.definitionId() + "#" + item.seed() + ">" + modifiers(item.explicits()) + " | " + item.frozenName() + " | " + traitsText;
    }

    private static String digest(CharSequence rolls) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(rolls.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ItemRoll rollAt(int tier, float rarity) {
        return new ItemRoll(tier, rarity, ItemRoll.PLAIN.modifierCount(), ItemRoll.Limits.AFFIX);
    }
}
