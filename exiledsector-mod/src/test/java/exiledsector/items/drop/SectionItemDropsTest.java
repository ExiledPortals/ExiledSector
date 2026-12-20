package exiledsector.items.drop;

import com.fs.starfarer.api.Global;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import exiledsector.items.ItemData;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.loot.DropType;
import exiledsector.loot.Loot;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.items.HullItemRows.row;
import static exiledsector.items.HullItemRows.uniqueRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SectionItemDropsTest {

    private static final int TRIALS = 20000;

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(ItemFixtures.subroutineRow("chip"))
                .put(row("bridge_basic", "bridge", "HULL_PERCENT:4:6"))
                .put(row("emitter_basic", "shield_generator", "HULL_PERCENT:4:6"))
                .put(uniqueRow("bridge_relic", "bridge", "HULL_PERCENT:4:6")));
        SalvageSiteDrops.register(new JSONArray()
                .put(new JSONObject().put("site", "station").put("chances", "1;0.5").put("hullItemUniqueChance", "0"))
                .put(new JSONObject().put("site", "empty").put("chances", "").put("hullItemUniqueChance", "0.5")));
    }

    @Test
    void hullItemRollsKeepTheirSalvageShareOfTheSiteCascadeAndOnlyDrawHullItemBasics() {
        Random random = new Random(5L);
        int[] itemCounts = new int[3];
        for (int i = 0; i < TRIALS; i++) {
            Loot loot = rollSectionItemLoot("station", random, ItemChances.BASE);
            itemCounts[loot.items().size()]++;
            for (ItemData item : loot.items()) {
                assertTrue(loot.schematics().isEmpty());
                assertTrue(Set.of("bridge_basic", "emitter_basic").contains(item.definitionId()), item.definitionId());
            }
        }

        double kept = SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE;
        double lost = 1 - kept;
        assertEquals(0.5 * lost + 0.5 * lost * lost, itemCounts[0] / (double) TRIALS, 0.02);
        assertEquals(0.5 * kept + 0.5 * 2 * kept * lost, itemCounts[1] / (double) TRIALS, 0.02);
        assertEquals(0.5 * kept * kept, itemCounts[2] / (double) TRIALS, 0.02);
    }

    @Test
    void frameworkRollsLeaveTheSiteRollUntouched() {
        Random first = new Random(9L);
        Random second = new Random(9L);
        List<ItemData> withoutHullItems = SalvageSiteDrops.roll("station", first, ItemChances.BASE, definition -> true);
        List<ItemData> withHullItems = SalvageSiteDrops.roll("station", second, ItemChances.BASE, definition -> true);
        rollSectionItemLoot("station", second, ItemChances.BASE);

        assertEquals(withoutHullItems, withHullItems);
    }

    @Test
    void basicsArePickedTypeFirstSoEveryTypeWithABasicIsEquallyLikely() {
        Random random = new Random(1L);
        Map<HullItemType, Integer> counts = new HashMap<>();
        for (int i = 0; i < TRIALS; i++) {
            counts.merge(DroppableDefinitions.pickSectionItemBasic(random).hullItemType(), 1, Integer::sum);
        }

        assertEquals(Set.of(HullItemType.BRIDGE, HullItemType.SHIELD_GENERATOR), counts.keySet());
        assertEquals(0.5, counts.get(HullItemType.BRIDGE) / (double) TRIALS, 0.02);
        assertNull(DroppableDefinitions.pickBasicOfKind(HullItemType.PHASE_COIL, random));
    }

    @Test
    void aSectionsQuantityAddsOnlyItsOwnTypeByItsPercent() {
        Random random = new Random(3L);
        ItemChances bridgeBonus = ItemChances.BASE.plusPercent(DropType.BRIDGE, 40f);
        Map<HullItemType, Integer> counts = new HashMap<>();
        for (int i = 0; i < TRIALS; i++) {
            for (ItemData item : rollSectionItemLoot("station", random, bridgeBonus).items()) {
                counts.merge(item.definition().hullItemType(), 1, Integer::sum);
            }
        }

        double keptPerType = 1.5 * SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE / 2;
        assertEquals(keptPerType, counts.get(HullItemType.SHIELD_GENERATOR) / (double) TRIALS, 0.03);
        assertEquals(keptPerType * 1.4, counts.get(HullItemType.BRIDGE) / (double) TRIALS, 0.03);
    }

    @Test
    void aBonusForATypeThatCannotDropChangesNothing() {
        ItemChances phaseCoilBonus = ItemChances.BASE.plusPercent(DropType.PHASE_COIL, 200f);

        assertEquals(rollSectionItemLoot("station", new Random(4L), ItemChances.BASE).items(),
                rollSectionItemLoot("station", new Random(4L), phaseCoilBonus).items());
        assertFalse(DroppableDefinitions.hasDroppableBasic(HullItemType.PHASE_COIL));
    }

    @Test
    void theExpectedCascadeCountSumsTheChanceOfReachingEachStep() {
        assertEquals(1.5f, SalvageSiteDrops.expectedCascadeCount(List.of(1f, 0.5f)), 0.0001f);
        assertEquals(0.75f, SalvageSiteDrops.expectedCascadeCount(List.of(0.5f, 0.5f, 0f)), 0.0001f);
    }

    @Test
    void sitesWithoutChancesOrRulesDropNoHullItemLoot() {
        assertTrue(rollSectionItemLoot("empty", new Random(1L), ItemChances.BASE).isEmpty());
        assertTrue(rollSectionItemLoot("unknown", new Random(1L), ItemChances.BASE).isEmpty());
        assertTrue(rollSectionItemLoot(null, new Random(1L), ItemChances.BASE).isEmpty());
    }

    private static Loot rollSectionItemLoot(String siteId, Random random, ItemChances chances) {
        return SectionItemDrops.rollSectionItemLoot(siteId, random, chances, definition -> ItemUnlock.canDrop(definition, Global.getSector()));
    }
}
