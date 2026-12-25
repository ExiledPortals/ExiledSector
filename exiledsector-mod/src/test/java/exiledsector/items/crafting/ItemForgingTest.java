package exiledsector.items.crafting;

import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.TestItemRows;
import exiledsector.items.TestItems;
import exiledsector.items.modifier.TestImplicits;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ItemForgingTest {

    private static final String PLATE = "forge_plate";
    private static final String RELIC = "forge_relic";
    private static final String DRAWBACK = "forge_drawback";

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(row(PLATE, "FLUX_CAPACITY_MULT:4:6; FLUX_DISSIPATION_MULT:4:6; HULL_MULT:4:6",
                        "SHIELD_DAMAGE_TAKEN_MULT:-15:-10; ARMOR_PERCENT:6:9"))
                .put(HullItemRows.uniqueRow(RELIC, "armor_plating", "HULL_MULT:4:6; ARMOR_PERCENT:6:9"))
                .put(row(DRAWBACK, "WEAPON_DAMAGE_PERCENT:-10:-5", "")));
        TestImplicits.loadSections(new JSONArray().put(new JSONObject().put("section", "armor_plating").put("implicits", "ARMOR_PERCENT:10:20")));
    }

    private static JSONObject row(String id, String prefixes, String suffixes) throws Exception {
        return HullItemRows.row(id, "armor_plating", prefixes, suffixes);
    }

    private static Item plate(RolledLine... effects) {
        return TestItems.withLines("plate", PLATE, 1L, List.of(effects));
    }

    private static List<String> effectNames(Item item) {
        return RolledModifier.lines(item.explicits()).stream().map(RolledLine::effectName).toList();
    }

    @Test
    void exciseRemovesTheChosenModifierButNeverAnImmutableOne() {
        Item item = plate(new RolledLine("FLUX_CAPACITY_MULT", 5f), new RolledLine("ARMOR_PERCENT", 7f));
        RolledModifier armor = item.explicits().get(1);
        item.replaceExplicits(List.of(item.explicits().get(0).asImmutable(), armor));

        assertEquals(List.of(ForgeChoice.modifier(armor)), ForgeOperation.EXCISE.choices(item));
        assertNotNull(ForgeOperation.EXCISE.forge(item, ForgeChoice.modifier(armor), ForgeInfusions.Source.NONE, new Random(1L)));
        assertEquals(List.of("FLUX_CAPACITY_MULT"), effectNames(item));
        assertEquals(ForgeOperation.REFUSAL_PREFIX + "excise", ForgeOperation.EXCISE.verdict(item, ForgeInfusions.Source.NONE).refusalKey());
    }

    @Test
    void perfectSetsEveryLineToTheBestEndForThePlayer() {
        Item item = plate(new RolledLine("FLUX_CAPACITY_MULT", 5f), new RolledLine("SHIELD_DAMAGE_TAKEN_MULT", -12f));

        assertNotNull(ForgeOperation.PERFECT.forge(item, ForgeChoice.modifier(item.explicits().get(1)), ForgeInfusions.Source.NONE, new Random(1L)));
        assertEquals(-15f, RolledModifier.lines(item.explicits()).get(1).magnitude(), "less shield damage taken is better");
        assertNotNull(ForgeOperation.PERFECT.forge(item, ForgeChoice.modifier(item.explicits().get(0)), ForgeInfusions.Source.NONE, new Random(1L)));
        assertEquals(6f, RolledModifier.lines(item.explicits()).get(0).magnitude());
        assertEquals(ForgeOperation.REFUSAL_PREFIX + "perfect", ForgeOperation.PERFECT.verdict(item, ForgeInfusions.Source.NONE).refusalKey());
    }

    @Test
    void perfectNeverOffersNorChangesAnImmutableModifier() {
        Item item = plate(new RolledLine("FLUX_CAPACITY_MULT", 5f), new RolledLine("ARMOR_PERCENT", 7f));
        RolledModifier immutableFlux = item.explicits().get(0).asImmutable();
        RolledModifier armor = item.explicits().get(1);
        item.replaceExplicits(List.of(immutableFlux, armor));

        assertEquals(List.of(ForgeChoice.modifier(armor)), ForgeOperation.PERFECT.choices(item));
        assertNull(ForgeOperation.PERFECT.forge(item, ForgeChoice.modifier(immutableFlux), ForgeInfusions.Source.NONE, new Random(1L)));
        assertEquals(immutableFlux, item.explicits().get(0));
        assertEquals(5f, RolledModifier.lines(item.explicits()).get(0).magnitude());
    }

    @Test
    void perfectingAHarmfulModifierMakesItAsMildAsItsRangeAllows() {
        Item item = TestItems.withLines("drawback", DRAWBACK, 1L, List.of(new RolledLine("WEAPON_DAMAGE_PERCENT", -8f)));

        assertNotNull(ForgeOperation.PERFECT.forge(item, ForgeChoice.modifier(item.explicits().get(0)), ForgeInfusions.Source.NONE, new Random(1L)));
        assertEquals(-5f, RolledModifier.lines(item.explicits()).get(0).magnitude());
    }

    @Test
    void aRollAlreadyPastTodaysRangeIsNeverPerfectedDownward() {
        Item item = plate(new RolledLine("FLUX_CAPACITY_MULT", 7f));

        assertEquals(ForgeOperation.REFUSAL_PREFIX + "perfect", ForgeOperation.PERFECT.verdict(item, ForgeInfusions.Source.NONE).refusalKey());
    }

    @Test
    void uniquesRefuseEveryProgramThatChangesWhichModifiersTheyHold() {
        Item relic = TestItems.withLines("relic", RELIC, 1L, List.of(new RolledLine("HULL_MULT", 5f), new RolledLine("ARMOR_PERCENT", 7f)));

        assertFalse(ForgeOperation.GRAFT.verdict(relic, ForgeInfusions.Source.NONE).allowed());
        assertFalse(ForgeOperation.EXCISE.verdict(relic, ForgeInfusions.Source.NONE).allowed());
        assertTrue(ForgeOperation.PERFECT.verdict(relic, ForgeInfusions.Source.NONE).allowed());
    }

    @Test
    void mirroredAndCorruptedItemsAreRefusedLikeNanoswarmsRefuseThem() {
        Item corrupted = plate(new RolledLine("FLUX_CAPACITY_MULT", 5f));
        corrupted.corrupt(CorruptionOutcome.NOTHING);

        assertEquals(ForgeOperation.REFUSAL_PREFIX + "corrupted", ForgeOperation.PERFECT.verdict(corrupted, ForgeInfusions.Source.NONE).refusalKey());
        assertEquals(ForgeOperation.REFUSAL_PREFIX + "loadFirst", ForgeOperation.PERFECT.verdict(null, ForgeInfusions.Source.NONE).refusalKey());
        assertNull(ForgeOperation.PERFECT.forge(corrupted, ForgeChoice.modifier(corrupted.explicits().get(0)), ForgeInfusions.Source.NONE, new Random(1L)));
    }
}
