package exiledsector.items.crafting;

import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.TestItemRows;
import exiledsector.items.TestItems;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ForgeInfusionsTest {

    private static final String PLATE = "infusion_plate";
    private static final String RELIC = "infusion_relic";
    private static final String INFUSION = "TIMEFLOW_PERCENT_TEST_INFUSION";
    private static final String CLASHING_INFUSION = "FLUX_CAPACITY_MULT_TEST_INFUSION";

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(modifierRow(INFUSION, "TIMEFLOW_PERCENT:3:5"))
                .put(modifierRow(CLASHING_INFUSION, "FLUX_CAPACITY_MULT:5:5")));
        TestItemRows.register(new JSONArray()
                .put(row(PLATE, "FLUX_CAPACITY_MULT:4:6; FLUX_DISSIPATION_MULT:4:6; HULL_MULT:4:6", "SHIELD_DAMAGE_TAKEN_MULT:-15:-10; ARMOR_PERCENT:6:9"))
                .put(HullItemRows.uniqueRow(RELIC, "armor_plating", "HULL_MULT:4:6")));
    }

    private static JSONObject modifierRow(String id, String lines) throws Exception {
        return new JSONObject().put("id", id).put("affix", "prefix").put("scopes", "hull_item").put("lines", lines).put("name", id);
    }

    private static JSONObject row(String id, String prefixes, String suffixes) throws Exception {
        return HullItemRows.row(id, "armor_plating", prefixes, suffixes);
    }

    private static Item plate(RolledLine... effects) {
        return TestItems.withLines("plate", PLATE, 1L, List.of(effects));
    }

    private static final ForgeInfusions.Source SOURCE = definition -> List.of(INFUSION);

    private static final ForgeInfusions.Source AT_LIMIT = new ForgeInfusions.Source() {
        @Override
        public List<String> modifiersFor(ItemDefinition definition) {
            return List.of(INFUSION);
        }

        @Override
        public boolean hasRoomFor(List<RolledModifier> present, String modifierId) {
            return false;
        }
    };

    private static String refusal(ForgeOperation operation, Item item, ForgeInfusions.Source source) {
        return operation.verdict(item, source).refusalKey();
    }

    static Stream<Arguments> infusingOperations() {
        return Stream.of(Arguments.of(ForgeOperation.INFUSE, "infuse."), Arguments.of(ForgeOperation.BIOME_INFUSE, "biome_infuse."));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("infusingOperations")
    void anInfusionAddsTheSourcesModifierOnceToAnItemWithRoom(ForgeOperation operation, String keyPrefix) {
        Item item = plate(new RolledLine("FLUX_CAPACITY_MULT", 5f));

        assertTrue(operation.verdict(item, SOURCE).allowed());
        assertFalse(operation.picksAChoice());
        assertEquals(List.of(ForgeChoice.WHOLE_ITEM), operation.choices(item, SOURCE));
        assertNotNull(operation.forge(item, ForgeChoice.WHOLE_ITEM, SOURCE, new Random(3L)));

        assertTrue(item.explicits().stream().anyMatch(rolled -> rolled.modifierId().equals(INFUSION)));
        assertEquals(ForgeOperation.REFUSAL_PREFIX + keyPrefix + "present", refusal(operation, item, SOURCE));
        assertNull(operation.forge(item, ForgeChoice.WHOLE_ITEM, SOURCE, new Random(3L)));
    }

    private static Stream<Arguments> refusedInfusions(ForgeOperation operation, String keyPrefix) {
        return Stream.of(
                Arguments.of(operation + ": a full side is refused instead of replacing a modifier", operation, keyPrefix + "full",
                        (Supplier<Item>) () -> plate(new RolledLine("FLUX_CAPACITY_MULT", 5f), new RolledLine("HULL_MULT", 5f)), SOURCE),
                Arguments.of(operation + ": a unique item", operation, keyPrefix + "unique",
                        (Supplier<Item>) () -> TestItems.withLines("relic", RELIC, 1L, List.of()), SOURCE),
                Arguments.of(operation + ": a clashing effect", operation, keyPrefix + "clash",
                        (Supplier<Item>) () -> plate(new RolledLine("FLUX_CAPACITY_MULT", 5f)),
                        (ForgeInfusions.Source) definition -> List.of(CLASHING_INFUSION)),
                Arguments.of(operation + ": a source with no infusion", operation, keyPrefix + "none",
                        (Supplier<Item>) ForgeInfusionsTest::plate, (ForgeInfusions.Source) definition -> List.of()),
                Arguments.of(operation + ": no source", operation, keyPrefix + "none",
                        (Supplier<Item>) ForgeInfusionsTest::plate, ForgeInfusions.Source.NONE),
                Arguments.of(operation + ": a source without room for its modifier", operation, keyPrefix + "limit",
                        (Supplier<Item>) () -> plate(new RolledLine("FLUX_CAPACITY_MULT", 5f)), AT_LIMIT));
    }

    static Stream<Arguments> refusedInfusions() {
        return infusingOperations().flatMap(arguments -> refusedInfusions((ForgeOperation) arguments.get()[0], (String) arguments.get()[1]));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedInfusions")
    void anInfusionTheItemCannotTakeIsRefusedUnderTheOperationsOwnKeyAndChangesNothing(String scenario, ForgeOperation operation, String reason,
            Supplier<Item> itemSupplier, ForgeInfusions.Source source) {
        Item item = itemSupplier.get();
        int explicitsBefore = item.explicits().size();

        assertEquals(ForgeOperation.REFUSAL_PREFIX + reason, refusal(operation, item, source));
        assertNull(operation.forge(item, ForgeChoice.WHOLE_ITEM, source, new Random(1L)));
        assertEquals(explicitsBefore, item.explicits().size());
    }

    @Test
    void anInfusionPassesOverACandidateTheItemCannotTakeForOneItCan() {
        Item item = plate(new RolledLine("FLUX_CAPACITY_MULT", 5f));
        ForgeInfusions.Source twoCandidates = definition -> List.of(CLASHING_INFUSION, INFUSION);

        assertTrue(ForgeOperation.BIOME_INFUSE.verdict(item, twoCandidates).allowed());
        assertNotNull(ForgeOperation.BIOME_INFUSE.forge(item, ForgeChoice.WHOLE_ITEM, twoCandidates, new Random(3L)));

        assertTrue(item.explicits().stream().anyMatch(rolled -> rolled.modifierId().equals(INFUSION)));
        assertEquals(ForgeOperation.REFUSAL_PREFIX + "biome_infuse.clash", refusal(ForgeOperation.BIOME_INFUSE, item, twoCandidates));
    }
}
