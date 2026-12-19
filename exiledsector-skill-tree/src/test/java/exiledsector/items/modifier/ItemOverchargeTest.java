package exiledsector.items.modifier;

import exiledsector.items.HullItemRows;
import exiledsector.items.ItemData;
import exiledsector.items.TestItemRows;
import exiledsector.items.TestItems;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemOverchargeTest {

    private static final String PLATE = "overcharge_plate";
    private static final String DRAWBACK = "overcharge_drawback";
    private static final String SCALED = "overcharge_scaled";
    private static final String FIXED = "overcharge_fixed";
    private static final String SMALL = "overcharge_small";
    private static final String BURN = "overcharge_burn";
    private static final String MILD = "overcharge_mild";

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(row(PLATE, "FLUX_CAPACITY_MULT:4:6; HULL_MULT:4:6", "SHIELD_DAMAGE_TAKEN_MULT:-15:-10"))
                .put(row(DRAWBACK, "WEAPON_DAMAGE_PERCENT:-10:-5", ""))
                .put(row(SCALED, "HULL_MULT:4/6/8/10", ""))
                .put(row(FIXED, "BURN_LEVEL_FLAT:1:1", ""))
                .put(row(SMALL, "BURN_LEVEL_FLAT:1:2", ""))
                .put(row(BURN, "BURN_LEVEL_FLAT:2:4", ""))
                .put(row(MILD, "WEAPON_DAMAGE_PERCENT:-2:-1", "")));
    }

    private static JSONObject row(String id, String prefixes, String suffixes) throws Exception {
        return HullItemRows.row(id, "armor_plating", prefixes, suffixes);
    }

    private static ItemData item(String definitionId, RolledLine... effects) {
        return ItemData.of(TestItems.withLines("plate", definitionId, 1L, List.of(effects)));
    }

    private static List<RolledModifier> overchargedModifiers(ItemData item) {
        return item.explicits().stream().filter(RolledModifier::overcharged).toList();
    }

    private static float wholeStepsPast(float betterEnd, boolean lowerIsBetter) {
        float past = betterEnd + (lowerIsBetter ? -1f : 1f) * Math.abs(betterEnd) * ItemOvercharge.PAST_TOP_FRACTION;
        return Math.signum(past) * (float) Math.floor(Math.abs(past));
    }

    @Test
    void oneModifierRollsItsFractionPastItsBestEndRoundedDownAndIsMarkedOvercharged() {
        for (long seed = 0; seed < 20; seed++) {
            ItemData item = item(PLATE, new RolledLine("FLUX_CAPACITY_MULT", 5f), new RolledLine("SHIELD_DAMAGE_TAKEN_MULT", -12f));

            ItemData overcharged = ItemOvercharge.overcharge(item, new Random(seed));

            List<RolledModifier> marked = overchargedModifiers(overcharged);
            assertEquals(1, marked.size());
            RolledLine line = marked.get(0).lines().get(0);
            assertEquals("FLUX_CAPACITY_MULT".equals(line.effectName()) ? wholeStepsPast(6f, false) : wholeStepsPast(-15f, true), line.magnitude(), 1e-4f,
                    "less shield damage taken is better, so it goes past the low end");
        }
    }

    @Test
    void aHarmfulModifierIsOverchargedTowardItsMildEnd() {
        ItemData overcharged = ItemOvercharge.overcharge(item(DRAWBACK, new RolledLine("WEAPON_DAMAGE_PERCENT", -8f)), new Random(1L));

        assertEquals(wholeStepsPast(-5f, false), overchargedModifiers(overcharged).get(0).lines().get(0).magnitude(), 1e-4f);
    }

    @Test
    void wholeNumberRangesStayWholeAndOnesThatWouldStallOrVanishAreNeverPicked() {
        ItemData burn = ItemOvercharge.overcharge(item(BURN, new RolledLine("BURN_LEVEL_FLAT", 3f)), new Random(1L));
        ItemData small = item(SMALL, new RolledLine("BURN_LEVEL_FLAT", 1f));

        assertEquals(wholeStepsPast(4f, false), overchargedModifiers(burn).get(0).lines().get(0).magnitude(), 1e-4f);
        assertSame(small, ItemOvercharge.overcharge(small, new Random(1L)));
        ItemData mild = item(MILD, new RolledLine("WEAPON_DAMAGE_PERCENT", -2f));
        assertSame(mild, ItemOvercharge.overcharge(mild, new Random(1L)));
    }

    @Test
    void anItemIsOverchargedOnlyOnceAndScaledOrFixedModifiersAreNeverPicked() {
        ItemData once = ItemOvercharge.overcharge(item(PLATE, new RolledLine("FLUX_CAPACITY_MULT", 5f), new RolledLine("HULL_MULT", 5f)),
                new Random(2L));

        assertSame(once, ItemOvercharge.overcharge(once, new Random(3L)));
        ItemData scaled = item(SCALED, new RolledLine("HULL_MULT", 4f));
        assertSame(scaled, ItemOvercharge.overcharge(scaled, new Random(3L)));
        ItemData fixed = item(FIXED, new RolledLine("BURN_LEVEL_FLAT", 1f));
        assertSame(fixed, ItemOvercharge.overcharge(fixed, new Random(3L)));
    }

    @Test
    void onlyHullItemsAreOverchargedThroughTheHullItemEntry() {
        ItemData plate = item(PLATE, new RolledLine("FLUX_CAPACITY_MULT", 5f));

        assertTrue(plate.isSectionItem());
        assertEquals(1, overchargedModifiers(ItemOvercharge.overchargeHullItem(plate, new Random(1L))).size());
        ItemData unknown = new ItemData("missing_definition", 1L);
        assertSame(unknown, ItemOvercharge.overchargeHullItem(unknown, new Random(1L)));
    }
}
