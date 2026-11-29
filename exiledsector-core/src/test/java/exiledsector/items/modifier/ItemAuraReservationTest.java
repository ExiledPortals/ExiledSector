package exiledsector.items.modifier;

import exiledsector.i18n.StyledText;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemKind;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemAuraReservationTest {

    private static final String RESERVED = "20% of flux capacity is reserved";
    private static final Modifier GRAVITY_DRAG = Modifier.single(ModifierSlot.PREFIX, ModifierLine.range("GRAVITY_DRAG_TIMEFLOW_MULT", 5f, 8f));
    private static final Modifier PHASED_GRAVITY_DRAG = Modifier.single(ModifierSlot.SUFFIX,
            ModifierLine.range("GRAVITY_DRAG_PHASED_TIMEFLOW_MULT", 10f, 15f));
    private static final ItemDefinition COIL = new ItemDefinition("coil", ItemKind.PHASE_COIL, "Coil", ItemDefinition.FALLBACK_ICON,
            1f, false, "", List.of(new PoolEntry(GRAVITY_DRAG, 1f)), List.of(new PoolEntry(PHASED_GRAVITY_DRAG, 1f)), "");

    @BeforeEach
    void setUp() throws Exception {
        ItemDefinitions.register(List.of(COIL));
        AuraReservations.register(new JSONArray().put(new JSONObject().put("aura", "gravity_drag").put("percent", "20")));
    }

    @AfterEach
    void tearDown() {
        ItemDefinitions.clear();
        AuraReservations.clear();
    }

    private static RolledModifier gravityDrag() {
        return RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("GRAVITY_DRAG_TIMEFLOW_MULT", 6f));
    }

    private static RolledModifier phasedGravityDrag() {
        return RolledModifier.single(ModifierSlot.SUFFIX, new RolledLine("GRAVITY_DRAG_PHASED_TIMEFLOW_MULT", 12f));
    }

    private static long reservationLines(List<StyledText> lines) {
        return lines.stream().filter(line -> line.plain().contains(RESERVED)).count();
    }

    @Test
    void anItemRollingBothGravityDragLinesShowsTheReservationOnce() {
        Item item = Item.create("coil_1", "coil", 1L, List.of(gravityDrag(), phasedGravityDrag()));

        assertEquals(1, reservationLines(item.effectLines(false)));
        assertEquals(1, reservationLines(item.effectLines(true)));
        assertTrue(item.effectLines(false).get(0).plain().contains(RESERVED));
    }

    @Test
    void anItemRollingOnlyThePhasedLineStillShowsTheReservation() {
        Item item = Item.create("coil_2", "coil", 1L, List.of(phasedGravityDrag()));

        assertEquals(1, reservationLines(item.effectLines(false)));
    }

    @Test
    void storageSearchLinesLeaveTheReservationOut() {
        Item item = Item.create("coil_4", "coil", 1L, List.of(gravityDrag(), phasedGravityDrag()));

        assertEquals(1, reservationLines(item.tooltipLines()));
        assertEquals(0, reservationLines(item.searchLines()));
        assertEquals(item.tooltipLines().size(), item.searchLines().size());
    }

    @Test
    void eachModifiersOwnLinesFollowTheWholeItem() {
        Item item = Item.create("coil_3", "coil", 1L, List.of(gravityDrag(), phasedGravityDrag()));

        assertEquals(1, reservationLines(item.explicitLines(item.explicits().get(0))));
        assertEquals(0, reservationLines(item.explicitLines(item.explicits().get(1))));
    }
}
