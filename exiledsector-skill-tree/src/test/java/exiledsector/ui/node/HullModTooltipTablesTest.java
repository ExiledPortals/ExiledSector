package exiledsector.ui.node;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.hullmods.BallisticRangefinder;
import com.fs.starfarer.api.impl.hullmods.MissileAutoloader;
import com.fs.starfarer.api.impl.hullmods.MissileAutoloader.ReloadCapacityData;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestHullSpec;
import exiledsector.ui.tooltip.TooltipTable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HullModTooltipTablesTest {

    private static WeaponSlotAPI slot(WeaponType type, WeaponSize size) {
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(slot.getWeaponType()).thenReturn(type);
        when(slot.getSlotSize()).thenReturn(size);
        return slot;
    }

    private static ShipHullSpecAPI hull(HullSize size, WeaponSlotAPI... slots) {
        ShipHullSpecAPI hull = TestHullSpec.of(size);
        when(hull.getAllWeaponSlotsCopy()).thenReturn(new ArrayList<>(List.of(slots)));
        return hull;
    }

    private static String bonus(float value) {
        return "+" + (int) value;
    }

    private static String whole(float value) {
        return String.valueOf((int) value);
    }

    private static SkillType placingHullMod(String hullModId) {
        return TestTrees.type(hullModId, hullModId, SkillTier.KEYSTONE).phantomHullModIds(List.of(hullModId)).build();
    }

    @Test
    void typesWithoutATableHullModGetNoTables() {
        ShipHullSpecAPI hull = hull(HullSize.FRIGATE);

        assertTrue(HullModTooltipTables.forType(placingHullMod("heavyarmor"), hull).isEmpty());
        assertTrue(HullModTooltipTables.forType(null, hull).isEmpty());
    }

    @Test
    void rangefinderHighlightsTheLargeRowWhenTheLargestBallisticSlotIsLarge() {
        ShipHullSpecAPI hull = hull(HullSize.CRUISER, slot(WeaponType.BALLISTIC, WeaponSize.MEDIUM),
                slot(WeaponType.BALLISTIC, WeaponSize.LARGE), slot(WeaponType.ENERGY, WeaponSize.LARGE));

        List<TooltipTable> tables = HullModTooltipTables.forType(placingHullMod("ballistic_rangefinder"), hull);

        assertEquals(2, tables.size());
        TooltipTable ballistic = tables.get(0);
        assertEquals("Ballistic weapon range", ballistic.heading());
        assertEquals(List.of("Largest b. slot", "Small wpn", "Medium wpn", "Range cap"), ballistic.headers());
        assertEquals(List.of("Small / Medium", bonus(BallisticRangefinder.BONUS_SMALL_1), "---", whole(BallisticRangefinder.BONUS_MAX_1)),
                ballistic.rows().get(0).cells());
        assertEquals(List.of("Large", bonus(BallisticRangefinder.BONUS_SMALL_3), bonus(BallisticRangefinder.BONUS_MEDIUM_3),
                whole(BallisticRangefinder.BONUS_MAX_3)), ballistic.rows().get(1).cells());
        assertFalse(ballistic.rows().get(0).highlighted());
        assertTrue(ballistic.rows().get(1).highlighted());

        TooltipTable hybrid = tables.get(1);
        float hybridMult = BallisticRangefinder.HYBRID_MULT;
        String hybridMin = bonus(BallisticRangefinder.HYBRID_BONUS_MIN);
        assertEquals(List.of("Small / Medium", bonus(BallisticRangefinder.BONUS_SMALL_1 * hybridMult), hybridMin, hybridMin,
                whole(BallisticRangefinder.BONUS_MAX_1)), hybrid.rows().get(0).cells());
        assertEquals(List.of("Large", bonus(BallisticRangefinder.BONUS_SMALL_3 * hybridMult), bonus(BallisticRangefinder.BONUS_MEDIUM_3 * hybridMult),
                hybridMin, whole(BallisticRangefinder.BONUS_MAX_3)), hybrid.rows().get(1).cells());
        assertTrue(hybrid.rows().get(1).highlighted());
    }

    @Test
    void rangefinderIgnoresDecorativeSlotsAndHighlightsNothingWithoutBallisticSlots() {
        WeaponSlotAPI decorative = slot(WeaponType.BALLISTIC, WeaponSize.LARGE);
        when(decorative.isDecorative()).thenReturn(true);

        assertNull(HullModTooltipTables.largestBallisticSlot(hull(HullSize.FRIGATE, decorative)));
        for (TooltipTable table : HullModTooltipTables.rangefinderTables(null)) {
            assertFalse(table.rows().get(0).highlighted());
            assertFalse(table.rows().get(1).highlighted());
        }
    }

    @Test
    void autoloaderListsOnlyThisHullSizesRowsAndHighlightsTheOneMatchingItsSmallMissileSlots() {
        ShipHullSpecAPI hull = hull(HullSize.CRUISER, slot(WeaponType.MISSILE, WeaponSize.SMALL),
                slot(WeaponType.MISSILE, WeaponSize.SMALL), slot(WeaponType.MISSILE, WeaponSize.SMALL),
                slot(WeaponType.MISSILE, WeaponSize.MEDIUM));

        List<TooltipTable> tables = HullModTooltipTables.forType(placingHullMod("missile_autoloader"), hull);

        TooltipTable table = tables.get(0);
        assertEquals("Reload capacity", table.heading());
        assertEquals(List.of("Ship size", "Small missiles", "Reload capacity"), table.headers());
        List<ReloadCapacityData> cruiserRows = MissileAutoloader.CAPACITY_DATA.stream().filter(data -> data.size == HullSize.CRUISER)
                .sorted(Comparator.comparingInt(data -> data.capacity)).toList();
        int smallMissileSlots = 3;
        assertEquals(cruiserRows.size(), table.rows().size());
        for (int index = 0; index < cruiserRows.size(); index++) {
            ReloadCapacityData data = cruiserRows.get(index);
            boolean matchesSlots = smallMissileSlots >= data.minW && (data.maxW < 0 || smallMissileSlots <= data.maxW);
            assertEquals(List.of("Cruiser", data.getWeaponsString(), String.valueOf(data.capacity)), table.rows().get(index).cells());
            assertEquals(matchesSlots, table.rows().get(index).highlighted());
        }
        assertEquals(1, table.rows().stream().filter(TooltipTable.Row::highlighted).count());
    }
}
